import argparse
import getpass
import hashlib
import os
import subprocess
import tempfile
from pathlib import Path

from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric import ec


def require_external(project, path):
    root = project.resolve(strict=True)
    path = path.resolve()
    if path == root or root in path.parents:
        raise ValueError('Private signing keys must be outside the project')
    return path


def public_spki(key):
    if not isinstance(key, ec.EllipticCurvePublicKey) or not isinstance(key.curve, ec.SECP256R1):
        raise ValueError('P-256 public key required')
    return key.public_bytes(serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo)


def pin(project, key):
    project = project.resolve(strict=True)
    assets = project / 'app/src/main/assets'
    if not assets.is_dir() or not (project / 'app/build.gradle').is_file():
        raise ValueError('Invalid Atlas project directory')
    target = assets / 'update_trust/manifest_p256.spki'
    if target.resolve() != target.absolute():
        raise ValueError('Symbolic trust path')
    raw = public_spki(key)
    if target.exists():
        if not target.is_file() or target.read_bytes() != raw:
            raise ValueError('Existing manifest key must not be replaced')
        return hashlib.sha256(raw).hexdigest()
    target.parent.mkdir(exist_ok=True)
    fd, temporary = tempfile.mkstemp(prefix='.manifest-', dir=target.parent)
    try:
        with os.fdopen(fd, 'wb') as stream:
            stream.write(raw)
            stream.flush()
            os.fsync(stream.fileno())
        os.link(temporary, target)
    finally:
        Path(temporary).unlink(missing_ok=True)
    return hashlib.sha256(raw).hexdigest()


def create_manifest(project, path, password):
    path = require_external(project, path)
    if len(password) < 12:
        raise ValueError('Use a passphrase of at least 12 characters')
    target = project.resolve(strict=True) / 'app/src/main/assets/update_trust/manifest_p256.spki'
    if target.exists():
        raise ValueError('A manifest key is already pinned')
    key = ec.generate_private_key(ec.SECP256R1())
    encoded = key.private_bytes(serialization.Encoding.PEM, serialization.PrivateFormat.PKCS8, serialization.BestAvailableEncryption(password))
    fd = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
    with os.fdopen(fd, 'wb') as stream:
        stream.write(encoded)
        stream.flush()
        os.fsync(stream.fileno())
    return pin(project, key.public_key())


def read_public(path):
    raw = path.read_bytes()
    return serialization.load_pem_public_key(raw) if raw.startswith(b'-----BEGIN PUBLIC KEY-----') else serialization.load_der_public_key(raw)


def create_apk(project, path, alias):
    path = require_external(project, path)
    if path.exists():
        raise FileExistsError(path)
    if not alias or alias.startswith('-'):
        raise ValueError('Invalid APK key alias')
    subprocess.run(['keytool', '-genkeypair', '-keystore', str(path), '-storetype', 'PKCS12', '-alias', alias, '-keyalg', 'RSA', '-keysize', '3072', '-sigalg', 'SHA256withRSA', '-validity', '10000'], check=True)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--project', type=Path, default=Path(__file__).resolve().parents[1])
    commands = parser.add_subparsers(dest='command', required=True)
    for name in ('create-manifest', 'pin-manifest', 'recover-manifest-public', 'create-apk'):
        command = commands.add_parser(name)
        command.add_argument('key', type=Path)
        if name == 'create-apk':
            command.add_argument('--alias', default='atlas-release')
    args = parser.parse_args()
    if args.command == 'create-manifest':
        password = getpass.getpass('Manifest key passphrase: ')
        if password != getpass.getpass('Repeat passphrase: '):
            raise ValueError('Passphrases differ')
        print(create_manifest(args.project, args.key, password.encode('utf-8')))
    elif args.command == 'pin-manifest':
        print(pin(args.project, read_public(args.key)))
    elif args.command == 'recover-manifest-public':
        path = require_external(args.project, args.key)
        key = serialization.load_pem_private_key(path.read_bytes(), getpass.getpass('Manifest key passphrase: ').encode('utf-8'))
        print(pin(args.project, key.public_key()))
    else:
        create_apk(args.project, args.key, args.alias)


if __name__ == '__main__':
    main()
