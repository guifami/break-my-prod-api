#!/usr/bin/env python3
"""Fine-tunes a small open model with LoRA to classify incidents, then merges the adapter into the model.

    pip install -r fine-tuning/requirements.txt
    python3 fine-tuning/generate_dataset.py
    python3 fine-tuning/train.py

A free Colab or Kaggle GPU is enough.
"""
import argparse
import pathlib

import torch
from datasets import load_dataset
from peft import LoraConfig
from transformers import AutoModelForCausalLM, AutoTokenizer
from trl import SFTConfig, SFTTrainer

ROOT = pathlib.Path(__file__).resolve().parent


def to_prompt_and_completion(row):
    """The loss only looks at the completion, so the model learns the label and not how to write logs."""
    return {"prompt": row["messages"][:-1], "completion": row["messages"][-1:]}


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--base", default="Qwen/Qwen2.5-0.5B-Instruct")
    parser.add_argument("--data", type=pathlib.Path, default=ROOT / "data" / "train.jsonl")
    parser.add_argument("--output", type=pathlib.Path, default=ROOT / "output")
    parser.add_argument("--epochs", type=float, default=2)
    parser.add_argument("--batch", type=int, default=8)
    parser.add_argument("--max-steps", type=int, default=-1, help="stop early, only to try the script")
    args = parser.parse_args()

    rows = load_dataset("json", data_files=str(args.data), split="train")
    rows = rows.map(to_prompt_and_completion, remove_columns=["messages"])
    tokenizer = AutoTokenizer.from_pretrained(args.base)
    half_precision = torch.cuda.is_available()
    model = AutoModelForCausalLM.from_pretrained(args.base, dtype=torch.float32)

    trainer = SFTTrainer(
        model=model,
        processing_class=tokenizer,
        train_dataset=rows,
        peft_config=LoraConfig(r=16, lora_alpha=32, lora_dropout=0.05, target_modules="all-linear",
                               task_type="CAUSAL_LM"),
        args=SFTConfig(
            output_dir=str(args.output / "checkpoints"),
            num_train_epochs=args.epochs,
            max_steps=args.max_steps,
            per_device_train_batch_size=args.batch,
            learning_rate=2e-4,
            max_length=2048,
            fp16=half_precision,
            bf16=False,
            logging_steps=10,
            save_strategy="no",
            report_to="none",
            seed=17,
        ),
    )
    trainer.train()

    merged = trainer.model.merge_and_unload()
    merged.save_pretrained(args.output / "merged")
    tokenizer.save_pretrained(args.output / "merged")
    print(f"Merged model saved in {args.output / 'merged'}")


if __name__ == "__main__":
    main()
