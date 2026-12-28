#!/usr/bin/env python3
"""Generator kode aktivasi offline untuk RafaDSP 2.0.

Garam (salt) dibaca dari local.properties -> license.salt agar tidak di-commit.
Jika tidak ada, memakai salt debug bawaan (sama dengan BuildConfig.LICENSE_SALT).

Contoh:
    python tools/generate_license.py --device A1B2-C3D4 --days 365
    python tools/generate_license.py --device A1B2-C3D4 --until 2027-12-31
"""

import argparse
import datetime as dt
import hashlib
import hmac
from pathlib import Path

DEFAULT_SALT = "rafadsp-debug-local-activation"


def read_salt() -> str:
    props = Path(__file__).resolve().parent.parent / "local.properties"
    if props.exists():
        for line in props.read_text(encoding="utf-8").splitlines():
            line = line.strip()
            if line.startswith("license.salt="):
                return line.split("=", 1)[1].strip().strip('"').strip("'")
    return DEFAULT_SALT


def normalize_device_code(device_code: str) -> str:
    cleaned = "".join(ch for ch in device_code.strip().upper() if ch.isalnum())
    if len(cleaned) == 8:
        return f"{cleaned[:4]}-{cleaned[4:]}"
    return device_code.strip().upper()


def generate(device_code: str, expires_on: dt.date, salt: str) -> str:
    code = normalize_device_code(device_code)
    epoch_day = (expires_on - dt.date(1970, 1, 1)).days
    payload = f"{code}|{epoch_day}".encode("utf-8")
    mac = hmac.new(salt.encode("utf-8"), payload, hashlib.sha256).hexdigest()[:8].upper()
    return f"RAFA-{expires_on.strftime('%Y%m%d')}-{mac}"


def main() -> None:
    parser = argparse.ArgumentParser(description="Buat kode aktivasi RafaDSP 2.0")
    parser.add_argument("--device", required=True, help="Kode perangkat dari aplikasi, mis. A1B2-C3D4")
    group = parser.add_mutually_exclusive_group()
    group.add_argument("--days", type=int, default=365, help="Masa aktif mulai hari ini (default: 365)")
    group.add_argument("--until", help="Tanggal kedaluwarsa YYYY-MM-DD")
    parser.add_argument("--salt", help="Override salt (default: local.properties / debug)")
    args = parser.parse_args()

    salt = args.salt or read_salt()
    today = dt.datetime.now(dt.timezone.utc).date()
    expires_on = dt.date.fromisoformat(args.until) if args.until else today + dt.timedelta(days=args.days)
    if expires_on < today:
        parser.error("Tanggal kedaluwarsa tidak boleh di masa lalu")
    print(generate(args.device, expires_on, salt))


if __name__ == "__main__":
    main()
