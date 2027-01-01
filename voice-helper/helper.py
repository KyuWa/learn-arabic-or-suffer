"""Arabic voice helper: turns a short Arabic recording from the game into text, on this computer only.

The game sends raw sound (16 kHz, 16 bit, mono) to http://127.0.0.1:17655/listen and gets {"text": ...}.
Nothing is written to disk and nothing leaves the computer. The speech model is downloaded once.
"""
import argparse, json, os, pathlib, sys, threading, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

HERE = pathlib.Path(__file__).resolve().parent
RATE, MAX_BYTES = 16000, 16000 * 2 * 12


class Ears:
    def __init__(self, size):
        self.size, self.model, self.message, self.lock = size, None, "loading the speech model", threading.Lock()

    def load(self):
        try:
            if os.environ.get("USTADH_TEST_TEXT"):
                self.model = "test"
            else:
                from faster_whisper import WhisperModel
                import numpy as np
                known = (HERE / "models").exists()
                self.message = "loading the speech model" if known else "downloading the speech model (once)"
                print(self.message + "...", flush=True)
                model = WhisperModel(self.size, device="cpu", compute_type="int8", cpu_threads=max(2, (os.cpu_count() or 4) // 2), download_root=str(HERE / "models"))
                list(model.transcribe(np.zeros(RATE, dtype="float32"), language="ar")[0])  # the first time is slow; do it now
                self.model = model
            self.message = "ready"
            print("Ready. Keep this window open while you play.", flush=True)
        except Exception as e:
            self.message = "could not load the speech model"
            print(f"{self.message}: {e}", file=sys.stderr, flush=True)

    def hear(self, pcm):
        if self.model == "test":
            return os.environ["USTADH_TEST_TEXT"]
        import numpy as np
        x = np.frombuffer(pcm[: len(pcm) // 2 * 2], dtype="<i2").astype("float32") / 32768
        peak = float(abs(x).max()) if len(x) else 0
        if peak < 0.01:
            return ""
        x = np.pad(x * min(20, 0.9 / peak), RATE // 4)
        with self.lock:
            parts, _ = self.model.transcribe(x, language="ar", beam_size=5, temperature=0.0, condition_on_previous_text=False, without_timestamps=True)
            return " ".join(p.text.strip() for p in parts if p.no_speech_prob < 0.8).strip()


def handler(ears, port):
    class Handler(BaseHTTPRequestHandler):
        timeout = 15

        def reply(self, code, data):
            body = json.dumps(data, ensure_ascii=False).encode()
            self.send_response(code)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Content-Length", str(len(body)))
            self.send_header("Connection", "close")
            self.end_headers()
            self.wfile.write(body)
            self.close_connection = True

        def allowed(self):
            """Only the game: web pages always send an Origin or a Sec-Fetch header, or a foreign host name."""
            ok = self.headers.get("Host") == f"127.0.0.1:{port}" and not self.headers.get("Origin") and not self.headers.get("Sec-Fetch-Site")
            if not ok:
                self.reply(403, {"error": "only the game may use this"})
            return ok

        def do_GET(self):
            if self.allowed():
                self.reply(*((200, {"helper": "ustadh", "ready": ears.model is not None, "message": ears.message}) if self.path == "/status" else (404, {})))

        def do_POST(self):
            if not self.allowed():
                return
            length = self.headers.get("Content-Length", "")
            if self.path != "/listen" or not length.isdigit() or not 0 < int(length) <= MAX_BYTES:
                return self.reply(400, {"error": "bad request"})
            if ears.model is None:
                return self.reply(503, {"error": ears.message})
            start = time.time()
            try:
                text = ears.hear(self.rfile.read(int(length)))
            except Exception as e:
                print(f"Problem: {e}", file=sys.stderr, flush=True)
                return self.reply(500, {"error": "could not understand the recording"})
            print(f"Heard in {time.time() - start:.1f} s: {text or '(nothing)'}", flush=True)
            self.reply(200, {"text": text})

        def log_message(self, *a):
            pass
    return Handler


if __name__ == "__main__":
    for s in (sys.stdout, sys.stderr):
        s.reconfigure(encoding="utf-8", errors="replace")
    a = argparse.ArgumentParser()
    a.add_argument("--model", default="small", choices=["base", "small", "medium"], help="medium understands more but is slower (1.5 GB)")
    a.add_argument("--port", type=int, default=17655)
    a = a.parse_args()
    ears = Ears(a.model)
    try:
        server = ThreadingHTTPServer(("127.0.0.1", a.port), handler(ears, a.port))
    except OSError:
        sys.exit("The helper is already running in another window.")
    threading.Thread(target=ears.load, daemon=True).start()
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
