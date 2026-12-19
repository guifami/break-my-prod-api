#!/usr/bin/env python3
"""Breaks the shop for real, approves the fix and scores the agents against the true root cause.

Needs both services running. Uses only the standard library.

    python3 evals/evaluate.py --rounds 3 --min-accuracy 0.9
"""
import argparse
import json
import sys
import time
import urllib.error
import urllib.request

SCENARIOS = ("MEMORY_LEAK", "DEADLOCK", "CONNECTION_LEAK", "MISSING_TIMEOUT")
DECIDED = ("AWAITING_APPROVAL", "FAILED", "EXPIRED")


def request(method, url, body=None):
    data = None if body is None else json.dumps(body).encode()
    call = urllib.request.Request(url, data, {"Content-Type": "application/json"}, method=method)
    with urllib.request.urlopen(call, timeout=60) as response:
        return json.loads(response.read() or "null")


def wait_for_decision(api, incident_id, timeout):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        incident = request("GET", f"{api}/api/incidents/{incident_id}")
        if incident["status"] in DECIDED:
            return incident
        time.sleep(0.25)
    raise TimeoutError(f"Incident {incident_id} had no decision after {timeout}s")


def run_once(api, scenario, timeout):
    started = time.monotonic()
    opened = request("POST", f"{api}/api/incidents", {"scenario": scenario})
    incident = wait_for_decision(api, opened["id"], timeout)
    seconds = time.monotonic() - started
    if incident["status"] == "AWAITING_APPROVAL":
        incident = request("POST", f"{api}/api/incidents/{opened['id']}/approval")
    timeline = request("GET", f"{api}/api/incidents/{opened['id']}/timeline")
    diagnosis = incident["diagnosis"] or {}
    return {
        "scenario": scenario,
        "found": diagnosis.get("rootCause", "-"),
        "correct": diagnosis.get("correct", False),
        "recovered": incident["status"] == "RESOLVED",
        "patch": incident["patch"] is not None,
        "objections": sum(event["type"] == "OBJECTION" for event in timeline),
        "tokens": incident["tokens"],
        "seconds": seconds,
    }


def mark(value):
    return "sim" if value else "não"


def report(results):
    lines = ["| Cenário | Diagnóstico | Acertou | Recuperou | Patch | Objeções | Tokens | Segundos |",
             "|---|---|---|---|---|---|---|---|"]
    lines += [f"| {r['scenario']} | {r['found']} | {mark(r['correct'])} | {mark(r['recovered'])} | {mark(r['patch'])} "
              f"| {r['objections']} | {r['tokens']} | {r['seconds']:.1f} |" for r in results]
    return "\n".join(lines)


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--api", default="http://localhost:8080")
    parser.add_argument("--rounds", type=int, default=1)
    parser.add_argument("--timeout", type=int, default=180)
    parser.add_argument("--min-accuracy", type=float, default=1.0)
    args = parser.parse_args()

    results = [run_once(args.api, scenario, args.timeout) for _ in range(args.rounds) for scenario in SCENARIOS]
    accuracy = sum(r["correct"] for r in results) / len(results)
    recovery = sum(r["recovered"] for r in results) / len(results)
    print(report(results))
    print(f"\nAcerto: {accuracy:.0%} · Recuperação: {recovery:.0%} · Execuções: {len(results)}")
    return 0 if accuracy >= args.min_accuracy else 1


if __name__ == "__main__":
    sys.exit(main())
