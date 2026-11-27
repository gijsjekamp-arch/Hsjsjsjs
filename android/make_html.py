"""Turn ../index.html (the Claude artifact page) into a standalone page for the Android app."""
import re, sys, os
here = os.path.dirname(os.path.abspath(__file__))
s = open(os.path.join(here, '..', 'index.html'), encoding='utf-8').read()
s = re.sub(r'<link[^>]*fonts\.(googleapis|gstatic)\.com[^>]*>\n?', '', s)
s = re.sub(r'<meta name="claude:[^>]*>\n?', '', s)
s = s.replace("local:'Opgeslagen in deze browser'", "local:'Opgeslagen op deze telefoon'")
head = ('<!doctype html><html lang="nl"><head><meta charset="utf-8">'
        '<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">'
        '<style>@font-face{font-family:Manrope;src:url(manrope.woff2) format("woff2");font-weight:200 800;font-display:swap}</style>'
        '</head><body>\n')
open(os.path.join(here, 'assets', 'index.html'), 'w', encoding='utf-8').write(head + s + '\n</body></html>\n')
print('assets/index.html written')
