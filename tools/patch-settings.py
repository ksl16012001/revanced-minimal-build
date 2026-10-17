"""Sửa settings.gradle.kts của revanced-patches để resolve plugin + patcher từ ~/.m2 (mavenLocal)
thay vì GitHub Packages (cần token). Chạy: python -I patch-settings.py <đường dẫn settings.gradle.kts>"""
import re
import sys

path = sys.argv[1]
s = open(path, encoding="utf-8").read()

if "mavenLocal" not in s:
    s = s.replace(
        "pluginManagement {\n    repositories {\n        gradlePluginPortal()",
        "pluginManagement {\n    repositories {\n        mavenLocal()\n        gradlePluginPortal()",
    )
    s = re.sub(
        r'\n        maven \{\n            name = "githubPackages"\n'
        r'            url = uri\("https://maven\.pkg\.github\.com/revanced/revanced-patches-gradle-plugin"\)\n'
        r'            credentials\(PasswordCredentials::class\)\n        \}\n',
        "\n",
        s,
    )
    s = re.sub(
        r'(plugins \{\n    id\("app\.revanced\.patches"\) version "[^"]+"\n\}\n)',
        r'\1\n// Offline build: use ~/.m2 (mavenLocal) instead of GitHub Packages.\n'
        r'@Suppress("UnstableApiUsage")\n'
        r'dependencyResolutionManagement.repositories.apply {\n'
        r'    removeIf { it.name == "githubPackages" }\n'
        r'    mavenLocal()\n}\n',
        s,
    )
    open(path, "w", encoding="utf-8").write(s)
    print("patched", path)
else:
    print("already patched", path)
