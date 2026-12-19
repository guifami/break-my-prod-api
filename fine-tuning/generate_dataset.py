#!/usr/bin/env python3
"""Creates the dataset that teaches a small model to classify incidents.

Training and test examples use different log templates and different services, so the test measures whether
the model learned the failure and not the sentence. The same seed always creates the same files.

    python3 fine-tuning/generate_dataset.py
"""
import argparse
import json
import pathlib
import random

ROOT = pathlib.Path(__file__).resolve().parent
PROMPT = ROOT.parent / "agent-infrastructure/src/main/resources/prompts/triage.md"

SERVICES = {
    "train": ["CartCache", "StockTransfer", "OrderStore", "PaymentDispatcher", "SessionRegistry", "LedgerPosting",
              "InvoiceRepository", "FreightClient"],
    "test": ["CouponCache", "SeatReservation", "CustomerRepository", "FraudCheckClient"],
}

# {s} service, {n} big number, {m} small number, {t} thread name, {u} other thread name
TEMPLATES = {
    "MEMORY_LEAK": {
        "train": ["WARN {s} holds {n} sessions and {n} KB, 0 sessions removed since startup",
                  "WARN {s} size is {n} and nothing was evicted in the last {m} hours",
                  "ERROR java.lang.OutOfMemoryError: Java heap space at {s}.remember",
                  "WARN GC pause of {n} ms, old generation still 97% full, biggest owner is {s}"],
        "test": ["WARN {s} grew to {n} entries while only {m} users are online",
                 "WARN Full GC freed {m} KB. {s} retains {n} KB"],
    },
    "DEADLOCK": {
        "train": ["INFO [{t}] {s} - account A locked, now waiting for account B",
                  "INFO [{u}] {s} - account B locked, now waiting for account A",
                  "ERROR Found one Java-level deadlock between {t} and {u} in {s}",
                  "WARN {t} has been WAITING for a lock held by {u} for {n} ms"],
        "test": ["INFO [{t}] {s} - row 12 held, blocked on row 15\nINFO [{u}] {s} - row 15 held, blocked on row 12",
                 "WARN {s}: {t} and {u} hold the lock the other one needs"],
    },
    "CONNECTION_LEAK": {
        "train": ["ERROR {s} - Connection is not available, request timed out after {n}ms (total={m}, active={m}, idle=0)",
                  "WARN Apparent connection leak detected in {s}, connection was never returned to the pool",
                  "ERROR {s} - NULL not allowed for column; active connections went from {m} to {m} and did not go down",
                  "ERROR {s} cannot get a JDBC connection, pool is exhausted"],
        "test": ["ERROR {s} - FATAL: remaining connection slots are reserved, idle=0",
                 "ERROR {s} - pool-1 timeout waiting for a connection, {m} in use by finished requests"],
    },
    "MISSING_TIMEOUT": {
        "train": ["INFO [{t}] {s} - waiting for the gateway to answer, {m} workers busy and {n} requests queued",
                  "WARN {s} queue has {n} items, all workers blocked in CompletableFuture.get",
                  "WARN {t} blocked in SocketInputStream.read for {n} ms inside {s}, no read timeout configured",
                  "INFO {s} requested order {n}, no response yet"],
        "test": ["WARN {s}: remote call started {n} ms ago and there is no deadline",
                 "INFO {s} backlog is {n}, every worker is stuck on the partner API"],
    },
    "UNKNOWN": {
        "train": ["INFO {s} processed {n} requests", "ERROR No space left on device while writing the log of {s}",
                  "ERROR PKIX path validation failed: certificate expired calling {s}",
                  "WARN {s} query took {n} ms, missing index suspected"],
        "test": ["WARN CPU at 99% for {m} minutes, {s} is RUNNABLE in a regular expression",
                 "ERROR {s} returned 403 Forbidden after a credentials rotation"],
    },
}
NOISE = ["INFO {s} started in {n} ms", "INFO health check answered in {m} ms", "DEBUG {s} cache hit",
         "INFO user logged in", "INFO nightly report finished in {n} ms"]


def metrics(label, rng):
    """Normal values for everything except what the failure changes."""
    values = {
        "cart.cache.entries": rng.randint(0, 900),
        "cart.cache.retained.kb": rng.randint(0, 9_000),
        "jvm.threads.deadlocked": 0,
        "db.pool.active": rng.randint(0, 2),
        "db.pool.idle": rng.randint(1, 3),
        "db.pool.max": rng.choice([3, 10, 20]),
        "payments.workers.active": rng.randint(0, 3),
        "payments.workers.max": 4,
        "payments.queue.size": 0,
    }
    if label == "MEMORY_LEAK":
        values["cart.cache.entries"] = rng.randint(2_000, 90_000)
        values["cart.cache.retained.kb"] = rng.randint(20_000, 900_000)
    elif label == "DEADLOCK":
        values["jvm.threads.deadlocked"] = rng.randint(2, 6)
    elif label == "CONNECTION_LEAK":
        values["db.pool.active"], values["db.pool.idle"] = values["db.pool.max"], 0
    elif label == "MISSING_TIMEOUT":
        values["payments.workers.active"] = 4
        values["payments.queue.size"] = rng.randint(3, 400)
    return values


def fill(template, service, rng):
    return template.format(s=service, n=rng.randint(1_000, 60_000), m=rng.randint(2, 9),
                           t=f"worker-{rng.randint(1, 4)}", u=f"worker-{rng.randint(5, 9)}")


def example(label, split, rng):
    """Same layout as EvidenceDossier.text(). Sometimes the metrics are missing, as in real life."""
    service = rng.choice(SERVICES[split])
    lines = [fill(t, service, rng) for t in rng.sample(TEMPLATES[label][split], rng.randint(1, 2))]
    lines += [fill(t, service, rng) for t in rng.sample(NOISE, rng.randint(0, 3))]
    rng.shuffle(lines)
    parts = []
    if rng.random() < 0.7:
        values = "\n".join(f"{name}={float(value)}" for name, value in sorted(metrics(label, rng).items()))
        parts.append(f"[metrics]\n{values}")
    parts.append("[logs]\n" + "\n".join(lines))
    return "\n\n".join(parts)


def dataset(split, per_label, rng):
    prompt = PROMPT.read_text(encoding="utf-8").strip()
    texts = {label: set() for label in TEMPLATES}
    for label, unique in texts.items():
        while len(unique) < per_label:
            unique.add(example(label, split, rng))
    rows = [{"messages": [{"role": "system", "content": prompt}, {"role": "user", "content": text},
                          {"role": "assistant", "content": label}]}
            for label, unique in texts.items() for text in sorted(unique)]
    rng.shuffle(rows)
    return rows


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--train", type=int, default=400, help="training examples per label")
    parser.add_argument("--test", type=int, default=40, help="test examples per label")
    parser.add_argument("--seed", type=int, default=17)
    parser.add_argument("--output", type=pathlib.Path, default=ROOT / "data")
    args = parser.parse_args()

    rng = random.Random(args.seed)
    args.output.mkdir(parents=True, exist_ok=True)
    for split, size in (("train", args.train), ("test", args.test)):
        rows = dataset(split, size, rng)
        path = args.output / f"{split}.jsonl"
        path.write_text("".join(json.dumps(row, ensure_ascii=False) + "\n" for row in rows), encoding="utf-8")
        print(f"{path.name}: {len(rows)} examples")


if __name__ == "__main__":
    main()
