import zipfile
from pyaxmlparser import APK

p = r"D:\Ai\DSH\程序\F2A-android\out\app-debug.apk"
z = zipfile.ZipFile(p)
for n in ["classes.dex", "classes2.dex", "classes3.dex"]:
    if n in z.namelist():
        t = z.read(n).decode("utf-8", "ignore")
        for k in ["local/f2a/totp", "MainActivity", "TOTP", "Backup"]:
            if k in t:
                print(n, "contains", k)

a = APK(p)
print("activities:", a.get_activities())
print("permissions:", a.get_permissions())
print("app icon:", a.get_app_icon())
