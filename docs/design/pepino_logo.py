"""Marca de Pepino+ (idea D3): la rodaja de Pepino IPTV con el aro abierto arriba a la derecha y un + en el hueco.

Genera las imágenes de la app (icono, banner de Android TV, logo del asistente y de la página del móvil) como HTML
con SVG y las convierte a PNG con Chromium (Playwright). Uso:

    python3 docs/design/pepino_logo.py SALIDA_TEMPORAL

La misma geometría está en core/ui/.../component/BrandMark.kt (si se cambia una, cambiar la otra).
"""
import json
import math
import os
import subprocess
import sys

GREEN = '#8FE27C'
# Geometría sobre un cuadrado de 100: aro de radio 42 y grosor 7,5; hueco de 72° centrado a -45° (arriba a la
# derecha); + centrado a radio 45 en esa diagonal, brazos de 10,5 y grosor 7; 8 semillas a 14,5 del centro.
RING_R, RING_W = 42, 7.5
GAP_CENTER, GAP = -45, 72
PLUS_R, PLUS_ARM, PLUS_W = 45, 10.5, 7
SEED_D, SEED_W, SEED_H = 14.5, 5.2, 10.5


def mark_svg(color=GREEN):
    a0 = math.radians(GAP_CENTER + GAP / 2)
    a1 = math.radians(GAP_CENTER - GAP / 2)
    x0, y0 = 50 + RING_R * math.cos(a0), 50 + RING_R * math.sin(a0)
    x1, y1 = 50 + RING_R * math.cos(a1), 50 + RING_R * math.sin(a1)
    ring = (f'<path d="M{x0:.3f},{y0:.3f} A{RING_R},{RING_R} 0 1 1 {x1:.3f},{y1:.3f}" fill="none" '
            f'stroke="{color}" stroke-width="{RING_W}" stroke-linecap="round"/>')
    seeds = ''.join(
        f'<ellipse cx="50" cy="{50 - SEED_D}" rx="{SEED_W / 2}" ry="{SEED_H / 2}" fill="{color}" '
        f'transform="rotate({i * 45} 50 50)"/>' for i in range(8))
    pc = math.radians(GAP_CENTER)
    cx, cy = 50 + PLUS_R * math.cos(pc), 50 + PLUS_R * math.sin(pc)
    plus = (f'<rect x="{cx - PLUS_ARM:.3f}" y="{cy - PLUS_W / 2:.3f}" width="{2 * PLUS_ARM}" height="{PLUS_W}" '
            f'rx="{PLUS_W / 2}" fill="{color}"/>'
            f'<rect x="{cx - PLUS_W / 2:.3f}" y="{cy - PLUS_ARM:.3f}" width="{PLUS_W}" height="{2 * PLUS_ARM}" '
            f'rx="{PLUS_W / 2}" fill="{color}"/>')
    return ring + seeds + plus


GLOW = '<defs><filter id="g" x="-30%" y="-30%" width="160%" height="160%"><feGaussianBlur stdDeviation="2.2" result="b"/>' \
       '<feMerge><feMergeNode in="b"/><feMergeNode in="SourceGraphic"/></feMerge></filter></defs>'


def icon_html(px):
    """Icono cuadrado con esquinas redondeadas, fondo verde muy oscuro y la marca con un leve brillo."""
    return f'''<div style="width:{px}px;height:{px}px;border-radius:{px * 0.22}px;overflow:hidden;
background:radial-gradient(circle at 50% 45%,#173A1D 0%,#0A140C 55%,#050A06 100%);display:flex;align-items:center;justify-content:center">
<svg width="{px * 0.72}" height="{px * 0.72}" viewBox="0 0 100 100">{GLOW}<g filter="url(#g)">{mark_svg()}</g></svg></div>'''


def banner_html(w, h, font):
    """Banner de Android TV: la marca arriba y «Pepino+» debajo (Manrope ExtraBold, el + en verde)."""
    return f'''<style>@font-face{{font-family:M;src:url("file://{font}")}}</style>
<div style="width:{w}px;height:{h}px;background:radial-gradient(circle at 50% 38%,#16301A 0%,#0A140C 50%,#050A06 85%);
display:flex;flex-direction:column;align-items:center;justify-content:center;gap:{h * 0.04}px">
<svg width="{h * 0.44}" height="{h * 0.44}" viewBox="0 0 100 100">{GLOW}<g filter="url(#g)">{mark_svg()}</g></svg>
<div style="font-family:M;font-weight:800;font-size:{h * 0.2}px;line-height:1;color:#fff">Pepino<span style="color:{GREEN};margin-left:{h * 0.025}px">+</span></div></div>'''


def main(out):
    root = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    font = os.path.join(root, 'core/ui/src/main/res/font/manrope_extrabold.ttf')
    jobs = []
    for d, px in [('mdpi', 48), ('hdpi', 72), ('xhdpi', 96), ('xxhdpi', 144), ('xxxhdpi', 192)]:
        jobs.append((icon_html(px), px, px, f'app/src/main/res/drawable-{d}/ic_launcher.png'))
    for d, (w, h) in [('xhdpi', (320, 180)), ('xxhdpi', (480, 270)), ('xxxhdpi', (640, 360))]:
        jobs.append((banner_html(w, h, font), w, h, f'app/src/main/res/drawable-{d}/banner.png'))
    jobs.append((icon_html(256), 256, 256, 'core/ui/src/main/res/drawable-nodpi/bambi_logo.png'))
    jobs.append((icon_html(192), 192, 192, 'feature/settings/src/main/assets/phone_config_logo.png'))
    os.makedirs(out, exist_ok=True)
    spec = []
    for i, (html, w, h, dest) in enumerate(jobs):
        p = os.path.join(out, f'{i}.html')
        with open(p, 'w') as f:
            f.write(f'<!doctype html><html><body style="margin:0;background:transparent">{html}</body></html>')
        spec.append({'html': p, 'w': w, 'h': h, 'dest': os.path.join(root, dest)})
    js = os.path.join(out, 'render.js')
    with open(js, 'w') as f:
        f.write('''const { chromium } = require('playwright');
const jobs = JSON.parse(process.argv[2]);
(async () => {
  const b = await chromium.launch();
  for (const j of jobs) {
    const p = await b.newPage({ viewport: { width: j.w, height: j.h }, deviceScaleFactor: 1 });
    await p.goto('file://' + j.html);
    await p.evaluate(() => document.fonts.ready);
    await p.screenshot({ path: j.dest, omitBackground: true, clip: { x: 0, y: 0, width: j.w, height: j.h } });
    await p.close();
  }
  await b.close();
})();
''')
    subprocess.run(['node', js, json.dumps(spec)], check=True)
    for s in spec:
        print(s['dest'])


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else '/tmp/pepino_logo')
