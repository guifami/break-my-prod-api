#!/usr/bin/env python3
"""Compares models on the same test set through any OpenAI-compatible API (Ollama, llama.cpp, Groq).

    python3 fine-tuning/evaluate.py --base-url http://localhost:11434/v1 \\
        --model qwen2.5:0.5b --model break-my-prod-triage

Set LLM_API_KEY if the server needs a key. Uses only the standard library.
"""
import argparse
import collections
import json
import os
import pathlib
import time
import urllib.request

LABELS = ("MEMORY_LEAK", "DEADLOCK", "CONNECTION_LEAK", "MISSING_TIMEOUT", "UNKNOWN")
DEFAULT_DATA = pathlib.Path(__file__).resolve().parent / "data" / "test.jsonl"


def parse_label(text):
    """Same rule as LlmAgents.parseLabel: the first known label wins, anything else is UNKNOWN."""
    return next((label for label in LABELS if label in text.upper()), "UNKNOWN")


def ask(base_url, model, messages):
    body = json.dumps({"model": model, "messages": messages, "temperature": 0, "max_tokens": 12}).encode()
    headers = {"Content-Type": "application/json", "User-Agent": "triage-eval/1.0",
               "Authorization": f"Bearer {os.environ.get('LLM_API_KEY', 'none')}"}
    request = urllib.request.Request(base_url.rstrip("/") + "/chat/completions", body, headers)
    with urllib.request.urlopen(request, timeout=120) as response:
        return json.load(response)["choices"][0]["message"]["content"] or ""


def f1(pairs, label):
    hits = sum(expected == found == label for expected, found in pairs)
    expected_total = sum(expected == label for expected, _ in pairs)
    found_total = sum(found == label for _, found in pairs)
    return 2 * hits / (expected_total + found_total) if expected_total + found_total else 0.0


def evaluate(base_url, model, rows):
    pairs, milliseconds = [], []
    for row in rows:
        *question, answer = row["messages"]
        started = time.perf_counter()
        found = parse_label(ask(base_url, model, question))
        milliseconds.append((time.perf_counter() - started) * 1000)
        pairs.append((answer["content"], found))
    mistakes = collections.Counter(pair for pair in pairs if pair[0] != pair[1])
    return {
        "model": model,
        "accuracy": sum(expected == found for expected, found in pairs) / len(pairs),
        "macro_f1": sum(f1(pairs, label) for label in LABELS) / len(LABELS),
        "median_ms": sorted(milliseconds)[len(milliseconds) // 2],
        "mistakes": mistakes.most_common(3),
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--base-url", default="http://localhost:11434/v1")
    parser.add_argument("--model", action="append", required=True, help="repeat to compare models")
    parser.add_argument("--data", type=pathlib.Path, default=DEFAULT_DATA)
    args = parser.parse_args()

    rows = [json.loads(line) for line in args.data.read_text(encoding="utf-8").splitlines()]
    print(f"{len(rows)} exemplos\n\n| Modelo | Acerto | Macro F1 | Mediana | Erros mais comuns |\n|---|---|---|---|---|")
    for model in args.model:
        result = evaluate(args.base_url, model, rows)
        mistakes = ", ".join(f"{expected} → {found} ({count})" for (expected, found), count in result["mistakes"])
        print(f"| {model} | {result['accuracy']:.1%} | {result['macro_f1']:.3f} | {result['median_ms']:.0f} ms "
              f"| {mistakes or '-'} |")


if __name__ == "__main__":
    main()
