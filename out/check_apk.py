import hashlib, sys, zipfile

p = sys.argv[1] if len(sys.argv) > 1 else r"D:\Ai\DSH\程序\F2A-android\out\app-debug.apk"
data = open(p, "rb").read()
print("size:", len(data), "sha256:", hashlib.sha256(data).hexdigest())
z = zipfile.ZipFile(p)
names = z.namelist()
print("entries:", len(names))
for n in names:
    if n.count("/") <= 1 or "mipmap" in n or "META-INF" in n:
        print("  ", n, z.getinfo(n).file_size)

print("\nmanifest present:", "AndroidManifest.xml" in names)
print("classes.dex present:", "classes.dex" in names)
print("resources.arsc present:", "resources.arsc" in names)
sig = [n for n in names if n.startswith("META-INF/") and (n.endswith(".RSA") or n.endswith(".SF") or n.endswith(".MF"))]
print("signature files:", sig)

# 简单字符串扫描 dex，确认包名/类名
dex = z.read("classes.dex")
for needle in [b"local.f2a.totp", b"MainActivity", b"TOTP", b"Backup", b"CountdownRingView"]:
    print(needle.decode(), "->", needle in dex)
