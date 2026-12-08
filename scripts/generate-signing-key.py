#!/usr/bin/env python3
"""Create a persistent local release key without overwriting existing material."""

import os
from pathlib import Path
import secrets
import subprocess


def main():
    root = Path(__file__).resolve().parents[1]
    directory = root / "keystore"
    store = directory / "keylab-release.p12"
    properties = directory / "keystore.properties"
    if store.exists() or properties.exists():
        raise SystemExit("Signing material already exists; reuse it for future releases.")
    os.umask(0o077)
    directory.mkdir(exist_ok=True)
    password = secrets.token_hex(32)
    os.putenv("KEYLAB_SIGNING_PASSWORD", password)
    subprocess.run([
        "keytool", "-genkeypair", "-noprompt", "-storetype", "PKCS12",
        "-keystore", str(store), "-alias", "keylab-release",
        "-storepass:env", "KEYLAB_SIGNING_PASSWORD",
        "-keypass:env", "KEYLAB_SIGNING_PASSWORD",
        "-keyalg", "RSA", "-keysize", "3072", "-sigalg", "SHA256withRSA",
        "-validity", "10000", "-dname", "CN=KeyLab Release, O=KeyLab",
    ], check=True)
    with properties.open("x", encoding="ascii") as output:
        output.write(
            "storeFile=keystore/keylab-release.p12\n"
            f"storePassword={password}\n"
            "keyAlias=keylab-release\n"
            f"keyPassword={password}\n"
        )
    subprocess.run([
        "keytool", "-exportcert", "-rfc", "-keystore", str(store),
        "-storepass:env", "KEYLAB_SIGNING_PASSWORD", "-alias", "keylab-release",
        "-file", str(directory / "keylab-release-certificate.crt"),
    ], check=True)
    print("Persistent signing material created in ignored keystore/.")


if __name__ == "__main__":
    main()
