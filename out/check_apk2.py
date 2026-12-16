import zipfile

p = r"D:\Ai\DSH\程序\F2A-android\out\app-debug.apk"
z = zipfile.ZipFile(p)
d = z.read("classes.dex").decode("utf-8", "ignore")
print("local/f2a/totp in dex:", "local/f2a/totp" in d)
print("MainActivity in dex:", "MainActivity" in d)

try:
    from pyaxmlparser import APK
    a = APK(p)
    print("package:", a.package)
    print("versionName:", a.version_name, "versionCode:", a.version_code)
    print("application:", a.application)
    print("minSdk:", a.get_min_sdk_version(), "targetSdk:", a.get_target_sdk_version())
except Exception as e:
    print("pyaxmlparser failed:", repr(e))
