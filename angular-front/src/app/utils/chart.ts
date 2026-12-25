/** Petits utilitaires de dessin SVG (sans dépendance) pour le tableau de bord. */

export interface Pt { x: number; y: number }

/** Courbe lissée (Catmull-Rom converti en Bézier) passant par tous les points. */
export function smoothPath(pts: Pt[]): string {
  if (pts.length === 0) return '';
  if (pts.length === 1) return `M${pts[0].x},${pts[0].y}`;
  let d = `M${pts[0].x},${pts[0].y}`;
  for (let i = 0; i < pts.length - 1; i++) {
    const p0 = pts[i - 1] ?? pts[i], p1 = pts[i], p2 = pts[i + 1], p3 = pts[i + 2] ?? p2;
    // les points de contrôle restent entre les deux ordonnées voisines : pas de dépassement (une courbe de comptage ne passe jamais sous zéro)
    const lo = Math.min(p1.y, p2.y), hi = Math.max(p1.y, p2.y);
    const clamp = (y: number) => Math.min(hi, Math.max(lo, y));
    const c1 = { x: p1.x + (p2.x - p0.x) / 6, y: clamp(p1.y + (p2.y - p0.y) / 6) };
    const c2 = { x: p2.x - (p3.x - p1.x) / 6, y: clamp(p2.y - (p3.y - p1.y) / 6) };
    d += ` C${c1.x.toFixed(1)},${c1.y.toFixed(1)} ${c2.x.toFixed(1)},${c2.y.toFixed(1)} ${p2.x},${p2.y}`;
  }
  return d;
}

export interface Arc { d: string; color: string; label: string; value: number }

/** Segments d'anneau : une portion par valeur non nulle (un seul segment = cercle plein). */
export function donutArcs(items: { label: string; value: number; color: string }[], r: number, cx: number, cy: number): Arc[] {
  const total = items.reduce((s, i) => s + i.value, 0);
  if (total === 0) return [];
  const live = items.filter((i) => i.value > 0);
  const gap = live.length > 1 ? 0.035 : 0; // radians entre deux segments
  let angle = -Math.PI / 2;
  return live.map((i) => {
    const sweep = (i.value / total) * Math.PI * 2;
    const a0 = angle + gap / 2, a1 = angle + sweep - gap / 2;
    angle += sweep;
    if (live.length === 1) {
      return { d: `M${cx},${cy - r} A${r},${r} 0 1 1 ${cx - 0.01},${cy - r}`, color: i.color, label: i.label, value: i.value };
    }
    const p = (a: number) => `${(cx + r * Math.cos(a)).toFixed(2)},${(cy + r * Math.sin(a)).toFixed(2)}`;
    return { d: `M${p(a0)} A${r},${r} 0 ${a1 - a0 > Math.PI ? 1 : 0} 1 ${p(a1)}`, color: i.color, label: i.label, value: i.value };
  });
}
