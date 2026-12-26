"""python3 tools/new-code.py [the number]
A number for the owner's test channel, and the point to put in Sealed.OWNER. The number is given to the owner and written nowhere."""
import hashlib, secrets, sys
from cryptography.hazmat.primitives.asymmetric import ec
from cryptography.hazmat.primitives.serialization import Encoding, PublicFormat
N = 0xffffffff00000000ffffffffffffffffbce6faada7179e84f3b9cac2fc632551
code = sys.argv[1] if len(sys.argv) > 1 else "".join(secrets.choice("0123456789") for _ in range(16))
raw = hashlib.pbkdf2_hmac("sha256", code.encode(), b"UrCar test channel 1", 600_000, 32)
key = ec.derive_private_key(int.from_bytes(raw, "big") % (N - 1) + 1, ec.SECP256R1())
print(code)
print(key.public_key().public_bytes(Encoding.X962, PublicFormat.UncompressedPoint).hex())
