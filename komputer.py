"""Buat HTML mandiri untuk komputer dari aset APK dan alamat server yang sama."""
from pathlib import Path
import re
root = Path(__file__).resolve().parent
page = (root / 'assets/admin.html').read_text(encoding='utf-8')
home = re.search(r'HOME="(https://script.google.com/macros/s/[-_a-zA-Z0-9]+/exec)"',
                 (root / 'MainActivity.java').read_text(encoding='utf-8'))[1]
desktop = (root / 'desktop.js').read_text(encoding='utf-8').replace('__HOME__', home)
assert page.count('/*DESKTOP*/') == 1 and "connect-src 'self';" in page
page = page.replace('/*DESKTOP*/', desktop).replace("connect-src 'self';",
    'connect-src https://script.google.com https://script.googleusercontent.com;')
(root / 'FQ_Admin_2.2.0.html').write_text(page, encoding='utf-8')
