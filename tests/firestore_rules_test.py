"""Exercise benchmark rules against the Firestore emulator, not production."""
import base64
import json
import time
from urllib.error import HTTPError
from urllib.request import Request, urlopen

PROJECT = "demo-dermascan"
BASE = f"http://127.0.0.1:8080/v1/projects/{PROJECT}/databases/research/documents"

def token(uid):
    def b64(value):
        return base64.urlsafe_b64encode(json.dumps(value).encode()).decode().rstrip("=")
    now = int(time.time())
    return b64({"alg": "none", "typ": "JWT"}) + "." + b64({
        "iss": f"https://securetoken.google.com/{PROJECT}", "aud": PROJECT,
        "sub": uid, "user_id": uid, "iat": now, "exp": now + 3600,
        "firebase": {"sign_in_provider": "anonymous"},
    }) + "."

def encode(value):
    if isinstance(value, str): return {"stringValue": value}
    if isinstance(value, int): return {"integerValue": str(value)}
    if isinstance(value, float): return {"doubleValue": value}
    if isinstance(value, list): return {"arrayValue": {"values": [encode(v) for v in value]}}
    raise TypeError(value)

def call(method, path, data=None, uid=None):
    headers = {"Content-Type": "application/json"}
    if uid: headers["Authorization"] = "Bearer " + token(uid)
    body = None if data is None else json.dumps({"fields": {k: encode(v) for k,v in data.items()}}).encode()
    try:
        with urlopen(Request(BASE + path, data=body, headers=headers, method=method), timeout=20) as response:
            return response.status
    except HTTPError as exc:
        return exc.code

if __name__ == "__main__":
    record = {"schema_version": 1, "device": "Test Device", "android_version": "Android 14", "abi": "arm64-v8a",
        "cpu_cores": 8, "model": "mobilenet_v3_small", "onnx_size_mb": 10.0, "onnx_runtime_version": "1.20.0",
        "app_version": "1.0.1", "timestamp_utc": "2026-12-09T00:00:00Z", "benchmark_scope": "onnx_session_run",
        "input": "bundled_sample_0", "warmup_runs": 3, "runs": 20, "samples_ms": [10.0] * 20,
        "mean_inference_ms": 10.0, "median_inference_ms": 10.0, "min_inference_ms": 10.0,
        "p95_inference_ms": 10.0, "estimated_runs_per_second": 100.0, "fps": 100.0, "owner_uid": "user-a"}
    path = "/benchmarks/12345678-1234-1234-1234-123456789abc"
    checks = [
        ("unauthenticated create", call("PATCH", path, record), 403),
        ("cross-owner create", call("PATCH", path, record, "user-b"), 403),
        ("valid create", call("PATCH", path, record, "user-a"), 200),
        ("repeat identical upload", call("PATCH", path, record, "user-a"), 200),
        ("cross-owner update", call("PATCH", path, record, "user-b"), 403),
        ("modified update", call("PATCH", path, {**record, "fps": 1.0}, "user-a"), 403),
        ("owner read", call("GET", path, uid="user-a"), 403),
        ("owner delete", call("DELETE", path, uid="user-a"), 403),
        ("additional field", call("PATCH", "/benchmarks/22345678-1234-1234-1234-123456789abc", {**record, "extra": "x"}, "user-a"), 403),
        ("invalid sample", call("PATCH", "/benchmarks/32345678-1234-1234-1234-123456789abc", {**record, "samples_ms": ["x"] * 20}, "user-a"), 403),
    ]
    for name, actual, expected in checks:
        print(f"{name}: {actual} (expected {expected})")
    if any(actual != expected for _, actual, expected in checks):
        raise SystemExit(1)
