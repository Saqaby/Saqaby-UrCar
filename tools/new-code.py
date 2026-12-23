"""A new number for the owner's test channel, and the point to put in Sealed.OWNER. The number is given to the owner and written nowhere."""
import hashlib, secrets
from cryptography.hazmat.primitives.asymmetric import ec
from cryptography.hazmat.primitives.serialization import Encoding, PublicFormat
N = 0xffffffff00000000ffffffffffffffffbce6faada7179e84f3b9cac2fc632551
code = "".join(secrets.choice("0123456789") for _ in range(16))
raw = hashlib.pbkdf2_hmac("sha256", code.encode(), b"UrCar test channel 1", 200_000, 32)
key = ec.derive_private_key(int.from_bytes(raw, "big") % (N - 1) + 1, ec.SECP256R1())
print(" ".join(code[i:i + 4] for i in range(0, 16, 4)))
print(key.public_key().public_bytes(Encoding.X962, PublicFormat.UncompressedPoint).hex())
