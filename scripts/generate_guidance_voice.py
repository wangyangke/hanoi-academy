"""Build the bundled gentle Mandarin female voice using macOS Tingting.

Uses local synthesis, slower delivery, a softened level and short fades.
The app plays these files offline; it needs no installed TTS voice at runtime.
"""
import array
import json
from pathlib import Path
import subprocess
import sys
import wave

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/assets/guidance"
LINES = {
    "encouragement": "慢慢想，没关系。小星星陪着你，可以先看看最上面的圆环。",
    "invitation": "想听一点线索吗？可以点小星星的线索按钮，我们一起试试看。",
    "rule": "没关系，我们慢慢来。一次只搬最上面的一个圆环，下面大，上面小。",
    "placement": "别着急。把圆环移到柱子上方，看到绿色光圈，再轻轻松开手。",
}


def main():
    ROOT.mkdir(parents=True, exist_ok=True)
    script = []
    for name, text in LINES.items():
        path = ROOT / f"{name}.wav"
        subprocess.run(["say", "-v", "Tingting", "-r", "150", "-o", str(path),
                        "--file-format=WAVE", "--data-format=LEI16@22050", text], check=True)
        with wave.open(str(path), "rb") as source:
            params = source.getparams()
            assert params.sampwidth == 2 and params.nchannels == 1
            samples = array.array("h", source.readframes(params.nframes))
        if sys.byteorder != "little":
            samples.byteswap()
        fade = round(params.framerate * .03)
        peak = max(abs(value) for value in samples) or 1
        gain = min(.82, 24000 / peak)
        for index, value in enumerate(samples):
            envelope = min(1, index / fade, (len(samples) - index - 1) / fade)
            samples[index] = round(value * gain * envelope)
        if sys.byteorder != "little":
            samples.byteswap()
        with wave.open(str(path), "wb") as target:
            target.setparams(params)
            target.writeframes(samples.tobytes())
        script.append({"asset": path.name, "text": text,
                       "durationMs": round(params.nframes / params.framerate * 1000),
                       "voice": "Tingting", "rate": 150, "pcmGain": gain, "playbackGain": .72})
    (ROOT / "script.json").write_text(json.dumps(script, ensure_ascii=False, indent=2) + "\n")
    print(json.dumps(script, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
