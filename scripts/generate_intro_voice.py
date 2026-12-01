"""Generate the accepted, bundled Mandarin introduction lines with macOS Tingting.

Use .scratch/intro-lines.json exported from design-spec.json. Runtime uses offline WAVs.
"""
import array
import argparse
import json
from pathlib import Path
import subprocess
import sys
import wave

ROOT = Path(__file__).resolve().parents[1]


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--asset", help="Regenerate one changed introduction while retaining other clips.")
    args = parser.parse_args()
    lines = json.loads((ROOT / ".scratch/intro-lines.json").read_text())
    script_path = ROOT / "app/src/main/assets/intro/script.json"
    receipts = json.loads(script_path.read_text()) if args.asset and script_path.exists() else []
    selected_lines = [line for line in lines if not args.asset or line["asset"] == args.asset]
    if not selected_lines:
        parser.error("asset is not present in the accepted introduction source")
    for line in selected_lines:
        path = ROOT / "app/src/main/assets" / line["asset"]
        path.parent.mkdir(parents=True, exist_ok=True)
        subprocess.run(["say", "-v", "Tingting", "-r", "150", "-o", str(path),
                        "--file-format=WAVE", "--data-format=LEI16@22050", line["transcript"]], check=True)
        with wave.open(str(path), "rb") as source:
            params = source.getparams()
            assert params.sampwidth == 2 and params.nchannels == 1
            samples = array.array("h", source.readframes(params.nframes))
        if sys.byteorder != "little":
            samples.byteswap()
        fade = round(params.framerate * .03)
        gain = min(.82, 24000 / (max(abs(v) for v in samples) or 1))
        for index, value in enumerate(samples):
            samples[index] = round(value * gain * min(1, index / fade, (len(samples) - index - 1) / fade))
        if sys.byteorder != "little":
            samples.byteswap()
        with wave.open(str(path), "wb") as target:
            target.setparams(params)
            target.writeframes(samples.tobytes())
        receipts = [receipt for receipt in receipts if receipt["asset"] != path.name]
        receipts.append(dict(asset=path.name, title=line["title"], text=line["transcript"],
                             durationMs=round(params.nframes / params.framerate * 1000),
                             voice="Tingting", rate=150, pcmGain=gain, playbackGain=.72))
    order = {Path(line["asset"]).name: index for index, line in enumerate(lines)}
    receipts.sort(key=lambda receipt: order[receipt["asset"]])
    script_path.write_text(json.dumps(receipts, ensure_ascii=False, indent=2) + "\n")
    print("Generated", len(selected_lines), "offline clips; bundled total", sum(x["durationMs"] for x in receipts), "ms")


if __name__ == "__main__":
    main()
