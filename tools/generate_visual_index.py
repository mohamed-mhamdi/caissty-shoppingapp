"""Generate the compact offline visual catalogue index bundled with Caissty."""

from __future__ import annotations

import argparse
import csv
import struct
import time
from pathlib import Path

import mediapipe as mp
import numpy as np
from PIL import Image


MAGIC = b"CVIX"
VERSION = 1


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser()
    parser.add_argument("--model", type=Path, required=True)
    parser.add_argument("--catalog", type=Path, required=True)
    parser.add_argument("--images", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    return parser.parse_args()


def main() -> None:
    args = parse_args()
    image_files: dict[str, Path] = {}
    for image_path in sorted(args.images.iterdir()):
        if image_path.is_file():
            code = image_path.stem.split("(", 1)[0]
            image_files.setdefault(code, image_path)

    products: list[tuple[str, Path]] = []
    with args.catalog.open("r", encoding="utf-8-sig", newline="") as catalog_file:
        for row in csv.DictReader(catalog_file):
            code = row["codeBarre"].strip()
            image_path = image_files.get(code)
            if code and image_path is not None:
                products.append((code, image_path))

    options = mp.tasks.vision.ImageEmbedderOptions(
        base_options=mp.tasks.BaseOptions(model_asset_path=str(args.model)),
        running_mode=mp.tasks.vision.RunningMode.IMAGE,
        quantize=True,
    )

    entries: list[tuple[str, bytes]] = []
    started = time.perf_counter()
    with mp.tasks.vision.ImageEmbedder.create_from_options(options) as embedder:
        for index, (code, image_path) in enumerate(products, start=1):
            try:
                with Image.open(image_path) as source_image:
                    rgb_pixels = np.asarray(source_image.convert("RGB"))
                image = mp.Image(
                    image_format=mp.ImageFormat.SRGB,
                    data=np.ascontiguousarray(rgb_pixels),
                )
                result = embedder.embed(image)
                embedding = result.embeddings[0].embedding
                if embedding.size:
                    entries.append((code, embedding.tobytes()))
            except Exception as error:  # Keep the rest of the catalogue usable.
                print(f"Skipped {image_path.name}: {error}")

            if index % 100 == 0 or index == len(products):
                print(f"Embedded {index}/{len(products)} images")

    if not entries:
        raise RuntimeError("No catalogue embeddings were generated")

    dimension = len(entries[0][1])
    if any(len(vector) != dimension for _, vector in entries):
        raise RuntimeError("The model returned inconsistent embedding dimensions")

    args.output.parent.mkdir(parents=True, exist_ok=True)
    with args.output.open("wb") as output:
        output.write(struct.pack("<4sHHI", MAGIC, VERSION, dimension, len(entries)))
        for code, vector in entries:
            encoded_code = code.encode("utf-8")
            output.write(struct.pack("<H", len(encoded_code)))
            output.write(encoded_code)
            output.write(vector)

    elapsed = time.perf_counter() - started
    print(
        f"Wrote {len(entries)} embeddings, {dimension} bytes each, "
        f"to {args.output} in {elapsed:.1f}s"
    )


if __name__ == "__main__":
    main()
