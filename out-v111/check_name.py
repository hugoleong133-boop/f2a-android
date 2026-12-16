from pyaxmlparser import APK

p = r"D:\Ai\DSH\程序\F2A-android\out-v111\app-debug.apk"
a = APK(p)
print("application repr:", repr(a.application))
print("equals expected:", a.application == "F2A\u8a49\u66f8".replace("\u8a49", "\u8b49"))
print("application == 'F2A\u8b49\u66f8':", a.application == "F2A\u8b49\u66f8")
print("package:", a.package, "version:", a.version_name, a.version_code)
