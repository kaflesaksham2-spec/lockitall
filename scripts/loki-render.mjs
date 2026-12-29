// Parametric vector illustrator for Loki the Lock expressions.
// Pure Node script: turns a spec (eyes, brows, mouth, accessories, extras, pose, body)
// into an Android VectorDrawable XML string. Used by generate-loki-assets.mjs.

export const PALETTE = {
  amber: '#FFB31A', gold: '#FFD24A', rose: '#FF9F87', crimson: '#E5533D',
  shadow: '#5B5F73', ice: '#9BDCF2', frost: '#EAF4FF', bronze: '#D98B3A', mint: '#8FE05A'
};
const BODY = '#FFB31A';
const FACE = '#1D1E15';
const CREAM = '#F3EFE1';
const GREEN = '#8FE05A';
const GLOSS = '#FFD45C';
const PINK = '#FF7B9C';
const BLUE = '#7FD8FF';
const RED = '#FF5A4A';
const DARK = '#3A2A1A';
const WHITE = '#FFFFFF';

const p = (d, fill = 'none', extra = '') =>
  `    <path android:fillColor="${fill}" android:pathData="${d}"${extra ? ' ' + extra : ''} />`;
const st = (d, color, w, extra = '') =>
  p(d, '#00000000', `android:strokeColor="${color}" android:strokeWidth="${w}" android:strokeLineCap="round" android:strokeLineJoin="round"${extra ? ' ' + extra : ''}`);
const cir = (cx, cy, r, fill, extra = '') =>
  p(`M${cx - r},${cy} a${r},${r} 0 1,0 ${2 * r},0 a${r},${r} 0 1,0 ${-2 * r},0`, fill, extra);
const ell = (cx, cy, rx, ry, fill, extra = '') =>
  p(`M${cx - rx},${cy} a${rx},${ry} 0 1,0 ${2 * rx},0 a${rx},${ry} 0 1,0 ${-2 * rx},0`, fill, extra);
const grp = (inner, attrs) => `  <group ${attrs}>\n${inner.join('\n')}\n  </group>`;

// ---------- Base character ----------
function baseLayers(layers, body) {
  layers.back.push(
    ell(48, 90, 33, 4.5, '#0F100B', 'android:fillAlpha="0.18"')
  );
  layers.base.push(
    p('M30,25 C30,11 66,11 66,25 L66,38 L58,38 L58,26 C58,18.5 38,18.5 38,26 L38,38 L30,38 Z', body),
    p('M22,37 L74,37 C79.2,37 83,40.8 83,46 L83,78 C83,84.2 78.2,89 72,89 L24,89 C17.8,89 13,84.2 13,78 L13,46 C13,40.8 16.8,37 22,37 Z', body),
    st('M20,55 C20.5,49 23.5,44.5 28,42', GLOSS, 3.2),
    p('M29,47 L67,47 C72,47 75,50 75,55 L75,70 C75,75 72,78 67,78 L29,78 C24,78 21,75 21,70 L21,55 C21,50 24,47 29,47 Z', FACE)
  );
}

// ---------- Eyes ----------
function eyes(layers, style) {
  const L = 35, R = 61, Y = 60;
  const l = layers.face;
  const dot = (x, y, r = 5.5, col = GREEN) => {
    l.push(cir(x, y, r, col), cir(x - 1.6, y - 1.8, 1.6, CREAM));
  };
  switch (style) {
    case 'dots': dot(L, Y); dot(R, Y); break;
    case 'happy':
      l.push(st(`M29,${Y + 1} Q35,${Y - 7} 41,${Y + 1}`, GREEN, 4), st(`M55,${Y + 1} Q61,${Y - 7} 67,${Y + 1}`, GREEN, 4)); break;
    case 'closed':
      l.push(st(`M29,${Y - 1} Q35,${Y + 5} 41,${Y - 1}`, GREEN, 4), st(`M55,${Y - 1} Q61,${Y + 5} 67,${Y - 1}`, GREEN, 4)); break;
    case 'sleepy':
      l.push(st(`M29,${Y} L41,${Y}`, GREEN, 4), st(`M55,${Y} L67,${Y}`, GREEN, 4), cir(35, Y + 2.6, 2.6, GREEN), cir(61, Y + 2.6, 2.6, GREEN)); break;
    case 'angry':
      l.push(cir(L, Y + 2, 4.6, RED), cir(R, Y + 2, 4.6, RED), st(`M28,${Y - 6} L42,${Y - 1}`, GLOSS, 3.4), st(`M68,${Y - 6} L54,${Y - 1}`, GLOSS, 3.4)); break;
    case 'wide':
      l.push(cir(L, Y, 7.4, WHITE), cir(R, Y, 7.4, WHITE), cir(L, Y, 3.8, GREEN), cir(R, Y, 3.8, GREEN), cir(L + 1.4, Y, 1.7, FACE), cir(R + 1.4, Y, 1.7, FACE)); break;
    case 'sparkle':
      l.push(star4(L, Y, 6.2, GLOSS), star4(R, Y, 6.2, GLOSS), cir(L, Y, 1.4, CREAM), cir(R, Y, 1.4, CREAM)); break;
    case 'heart':
      l.push(heart(L, Y + 1, 5.6, PINK), heart(R, Y + 1, 5.6, PINK)); break;
    case 'star':
      l.push(star5(L, Y, 6.4, GLOSS), star5(R, Y, 6.4, GLOSS)); break;
    case 'spiral':
      l.push(st(`M35,${Y} m-4,0 a4,4 0 1,1 4,4 a3,3 0 1,1 -3,-2`, GREEN, 2.4), st(`M61,${Y} m-4,0 a4,4 0 1,1 4,4 a3,3 0 1,1 -3,-2`, GREEN, 2.4)); break;
    case 'x':
      l.push(st(`M30,55 L40,65 M40,55 L30,65`, GREEN, 3.4), st(`M56,55 L66,65 M66,55 L56,65`, GREEN, 3.4)); break;
    case 'suspicious':
      l.push(cir(L, Y + 1, 3.4, GREEN), st(`M55,${Y} L67,${Y}`, GREEN, 4), cir(60, Y + 2.4, 2.2, GREEN)); break;
    case 'side':
      l.push(cir(L + 3, Y + 1, 4.6, GREEN), cir(R + 3, Y + 1, 4.6, GREEN), cir(L + 2, Y + 1, 1.4, CREAM), cir(R + 2, Y + 1, 1.4, CREAM)); break;
    case 'crying':
      l.push(cir(L, Y - 1, 4.4, GREEN), cir(R, Y - 1, 4.4, GREEN), p(`M31,${Y + 2} L38,${Y + 2} L37,83 C34,85 32,83 32,81 Z`, BLUE), p(`M58,${Y + 2} L65,${Y + 2} L64,83 C61,85 59,83 59,81 Z`, BLUE)); break;
    case 'wink':
      l.push(st(`M29,${Y + 1} Q35,${Y - 7} 41,${Y + 1}`, GREEN, 4), cir(R, Y, 5.2, GREEN), cir(R - 1.5, Y - 1.6, 1.5, CREAM)); break;
    case 'focused':
    case 'determined':
      l.push(st(`M28,${Y - 2} L42,${Y + 3}`, GREEN, 4.4), st(`M68,${Y - 2} L54,${Y + 3}`, GREEN, 4.4), cir(L + 2, Y + 1, 1.6, CREAM), cir(R - 2, Y + 1, 1.6, CREAM)); break;
    case 'cute':
      l.push(cir(L, Y, 6.2, GREEN), cir(R, Y, 6.2, GREEN), cir(L - 2, Y - 2, 2.2, CREAM), cir(R - 2, Y - 2, 2.2, CREAM), ell(26, 68, 4.2, 2.4, PINK), ell(70, 68, 4.2, 2.4, PINK)); break;
    case 'soft':
      l.push(st(`M29,${Y} Q35,${Y - 5} 41,${Y}`, GREEN, 3.6), st(`M55,${Y} Q61,${Y - 5} 67,${Y}`, GREEN, 3.6)); break;
    default: dot(L, Y); dot(R, Y);
  }
}

// ---------- Brows ----------
function brows(layers, style) {
  if (!style || style === 'none') return;
  const l = layers.face;
  const map = {
    raised: [`M28,49 Q34,45 41,48`, `M55,48 Q62,45 68,49`],
    angry: [`M28,50 L42,55`, `M68,50 L54,55`],
    sad: [`M28,54 Q34,51 41,49`, `M55,49 Q62,51 68,54`],
    flat: [`M29,51 L41,51`, `M55,51 L67,51`],
    one_up: [`M28,48 Q34,44 41,47`, `M55,52 L67,52`],
    down: [`M28,48 Q34,52 41,54`, `M55,54 Q62,52 68,48`],
    thin: [`M30,50 Q35,48 40,50`, `M56,50 Q61,48 66,50`]
  };
  const pair = map[style] || map.raised;
  l.push(st(pair[0], GLOSS, 3.2), st(pair[1], GLOSS, 3.2));
}

// ---------- Mouth ----------
function mouth(layers, style) {
  if (!style || style === 'none') return;
  const l = layers.face;
  switch (style) {
    case 'smile': l.push(st('M38,69 Q48,78 58,69', CREAM, 4)); break;
    case 'smirk': l.push(st('M38,72 Q49,77 60,67', CREAM, 4)); break;
    case 'frown': l.push(st('M39,74 Q48,66 57,74', CREAM, 4)); break;
    case 'flat': l.push(st('M40,72 L56,72', CREAM, 4)); break;
    case 'tiny': l.push(st('M43,71 Q48,75 53,71', CREAM, 3.6)); break;
    case 'big':
    case 'open':
      l.push(p('M34,66 Q48,87 62,66 Z', CREAM), p('M42,78 Q48,83 54,78 Q48,75 42,78 Z', '#E8795B')); break;
    case 'grin': l.push(p('M35,66 Q48,84 61,66 Z', CREAM), st('M37,68 L59,68', FACE, 1.6)); break;
    case 'o': l.push(ell(48, 72, 4.2, 5, CREAM), ell(48, 72, 2, 2.6, FACE)); break;
    case 'wide_o': l.push(ell(48, 72, 6.4, 8.6, CREAM), ell(48, 72, 3.2, 4.4, FACE)); break;
    case 'wavy': l.push(st('M37,72 Q42,67 48,72 Q54,77 59,72', CREAM, 3.6)); break;
    case 'pout': l.push(st('M42,74 Q48,68 54,74', CREAM, 3.8)); break;
    case 'sad_open': l.push(ell(48, 73, 4.6, 6, CREAM), ell(48, 73, 2, 2.4, FACE)); break;
    case 'tongue': l.push(st('M38,69 Q48,77 58,69', CREAM, 4), p('M45,74 Q48,80 51,74 Z', PINK)); break;
    case 'smug': l.push(st('M39,71 Q48,75 56,69', CREAM, 4), st('M56,69 Q59,68 60,66', CREAM, 3)); break;
    case 'whistle': l.push(ell(52, 71, 3.4, 4, CREAM), ell(52, 71, 1.5, 1.8, FACE)); break;
    default: l.push(st('M38,69 Q48,78 58,69', CREAM, 4));
  }
}

// ---------- Shape helpers ----------
function star4(cx, cy, r, fill) {
  const k = r * 0.34;
  return p(`M${cx},${cy - r} L${cx + k},${cy - k} L${cx + r},${cy} L${cx + k},${cy + k} L${cx},${cy + r} L${cx - k},${cy + k} L${cx - r},${cy} L${cx - k},${cy - k} Z`, fill);
}
function star5(cx, cy, r, fill) {
  const pts = [];
  for (let i = 0; i < 10; i++) {
    const a = -Math.PI / 2 + i * Math.PI / 5;
    const rr = i % 2 === 0 ? r : r * 0.45;
    pts.push(`${(cx + Math.cos(a) * rr).toFixed(1)},${(cy + Math.sin(a) * rr).toFixed(1)}`);
  }
  return p(`M${pts.join(' L')} Z`, fill);
}
function heart(cx, cy, r, fill) {
  const d = `M${cx},${cy + r * 0.9} C${cx - r * 1.5},${cy - r * 0.2} ${cx - r * 0.7},${cy - r * 1.3} ${cx},${cy - r * 0.4} C${cx + r * 0.7},${cy - r * 1.3} ${cx + r * 1.5},${cy - r * 0.2} ${cx},${cy + r * 0.9} Z`;
  return p(d, fill);
}
function bolt(x, y, scale, fill) {
  return p(`M${x + 4 * scale},${y} L${x - 3 * scale},${y + 9 * scale} L${x + 1 * scale},${y + 9 * scale} L${x - 1 * scale},${y + 17 * scale} L${x + 7 * scale},${y + 7 * scale} L${x + 2.5 * scale},${y + 7 * scale} Z`, fill);
}
function drop(x, y, w, h, fill) {
  return p(`M${x},${y} C${x},${y} ${x + w},${y + h * 0.6} ${x + w},${y + h * 0.78} C${x + w},${y + h} ${x},${y + h} ${x},${y + h} C${x},${y + h} ${x - w},${y + h} ${x - w},${y + h * 0.78} C${x - w},${y + h * 0.6} ${x},${y} ${x},${y} Z`, fill);
}
function snowflake(x, y, r, color) {
  return st(`M${x - r},${y} H${x + r} M${x},${y - r} V${y + r} M${x - r * 0.7},${y - r * 0.7} L${x + r * 0.7},${y + r * 0.7} M${x + r * 0.7},${y - r * 0.7} L${x - r * 0.7},${y + r * 0.7}`, color, 2.2);
}
function leaf(x, y, w, h, fill) {
  return p(`M${x},${y + h} C${x - w},${y} ${x},${y} ${x + w},${y - h * 0.2} C${x + w},${y + h * 0.7} ${x + w * 0.3},${y + h} ${x},${y + h} Z`, fill);
}

// ---------- Accessories ----------
function accessories(layers, names, spec) {
  const body = spec.body || 'amber';
  for (const a of names || []) {
    switch (a) {
      case 'cape':
        layers.back.push(p('M25,42 L12,78 L26,88 L34,46 Z', spec.capeColor || '#E5533D'), p('M71,42 L84,78 L70,88 L62,46 Z', spec.capeColor || '#E5533D'));
        break;
      case 'crown':
        layers.head.push(p('M30,24 L28,9 L38,16 L48,6 L58,16 L68,9 L66,24 Z', GLOSS), cir(48, 16, 2.6, PINK), cir(36, 17, 1.8, BLUE), cir(60, 17, 1.8, BLUE));
        break;
      case 'laurel':
        layers.head.push(leaf(24, 24, 6, 10, '#58A700'), leaf(72, 24, 6, 10, '#58A700'), leaf(30, 16, 5, 8, '#8FE05A'), leaf(66, 16, 5, 8, '#8FE05A'));
        break;
      case 'glasses':
        layers.over.push(st('M27,54 H43 V66 H27 Z M53,54 H69 V66 H53 Z M43,60 H53', GLOSS, 2.8), cir(35, 60, 2, '#00000000'));
        break;
      case 'round_glasses':
        layers.over.push(cir(35, 60, 8.6, '#00000000', `android:strokeColor="${GLOSS}" android:strokeWidth="2.6"`), cir(61, 60, 8.6, '#00000000', `android:strokeColor="${GLOSS}" android:strokeWidth="2.6"`), st('M43.6,60 H52.4', GLOSS, 2.6));
        break;
      case 'shades':
        layers.over.push(p('M25,54 H45 L43,65 H29 Z M51,54 H71 L67,65 H53 Z', '#20242E'), st('M45,57 H51', '#20242E', 3), st('M28,56 L33,56', '#7FD8FF', 2.2, 'android:strokeAlpha="0.7"'));
        break;
      case 'headphones':
        layers.head.push(st('M20,50 C18,22 78,22 76,50', '#2F3445', 4.5), p('M14,50 C14,46 25,46 25,50 V68 C25,72 14,72 14,68 Z', spec.accColor || '#1CB0F6'), p('M82,50 C82,46 71,46 71,50 V68 C71,72 82,72 82,68 Z', spec.accColor || '#1CB0F6'));
        break;
      case 'headband':
        layers.head.push(p('M17,41 L79,41 L79,48 L17,48 Z', spec.accColor || '#FF5A4A'), p('M75,44 L88,38 L87,44 L76,48 Z', spec.accColor || '#FF5A4A'));
        break;
      case 'ninja_mask':
        layers.over.push(p('M22,65 L74,65 L73,78 L23,78 Z', '#262A36'), p('M60,47 L88,39 L89,45 L66,52 Z', '#262A36'));
        break;
      case 'detective_hat':
        layers.head.push(p('M18,38 L78,38 L74,34 L64,30 L58,16 L38,16 L32,30 L22,34 Z', '#7A5230'), p('M32,30 L64,30 L64,36 L32,36 Z', '#3A2A1A'), st('M60,20 L73,31', GLOSS, 3));
        break;
      case 'wizard_hat':
        layers.head.push(p('M22,38 L78,38 L50,6 Z', '#5B5CE2'), p('M17,38 H83 V43 H17 Z', '#3F3FB0'), star4(52, 22, 4, GLOSS), star4(44, 32, 2.6, GLOSS));
        break;
      case 'party_hat':
        layers.head.push(p('M32,37 L48,6 L64,37 Z', '#FF5A8A'), p('M36,30 L52,30 L48,20 Z', GLOSS), cir(48, 5, 4, '#1CB0F6'));
        break;
      case 'santa_hat':
        layers.head.push(p('M24,36 C26,12 56,6 70,26 L78,34 Z', '#E5533D'), p('M22,34 H78 V40 H22 Z', CREAM), cir(79, 33, 4.6, CREAM));
        break;
      case 'nightcap':
        layers.head.push(p('M26,36 C26,10 54,4 78,28 L76,34 Z', '#5B5CE2'), p('M22,34 H78 V40 H22 Z', '#C9A7E8'), cir(79, 30, 4.6, CREAM), star4(50, 22, 3.4, GLOSS));
        break;
      case 'halo':
        layers.head.push(ell(48, 12, 20, 5, '#00000000', `android:strokeColor="${GLOSS}" android:strokeWidth="3.4"`));
        break;
      case 'scarf':
        layers.head.push(p('M19,39 H77 V48 H19 Z', '#58A700'), p('M60,46 H71 L69,64 H60 Z', '#58A700'), st('M21,43 H75', '#8FE05A', 2));
        break;
      case 'winter_scarf':
        layers.head.push(p('M19,39 H77 V48 H19 Z', '#1CB0F6'), p('M60,46 H71 L69,62 H60 Z', '#1CB0F6'), st('M23,42 H73 M23,46 H73', CREAM, 1.6));
        break;
      case 'bowtie':
        layers.front.push(p('M32,82 L48,89 L32,96 Z', '#E5533D'), p('M64,82 L48,89 L64,96 Z', '#E5533D'));
        break;
      case 'medal':
        layers.front.push(p('M40,78 L48,90 L56,78 Z', '#1CB0F6'), cir(48, 89, 7, GLOSS), star4(48, 89, 4.2, '#C99700'));
        break;
      case 'book':
        layers.front.push(p('M60,72 L80,66 L82,82 L62,88 Z', '#7A5230'), p('M62,74 L78,69 L80,80 L63,85 Z', CREAM), st('M71,72 V84', '#B9B2A0', 1.4));
        break;
      case 'dumbbell':
        layers.front.push(st('M72,74 H86', '#4B4B4B', 4), p('M68,68 H74 V80 H68 Z', '#2F3445'), p('M84,66 H90 V82 H84 Z', '#2F3445'));
        break;
      case 'magnifier':
        layers.front.push(cir(74, 30, 9.5, '#00000000', `android:strokeColor="${GLOSS}" android:strokeWidth="3"`), st('M81,37 L90,46', '#7A5230', 4), st('M69,26 Q72,24 75,25', BLUE, 2.2));
        break;
      case 'lightbulb':
        layers.head.push(cir(78, 16, 8, GLOSS), p('M75,23 H81 L80,29 H76 Z', '#777777'), st('M75,16 L78,20 L81,16', '#FFF3B0', 1.8), st('M70,9 L72,11 M86,9 L84,11 M78,4 V6', GLOSS, 2));
        break;
      case 'coffee':
        layers.front.push(p('M68,68 H86 L83,86 H71 Z', CREAM), p('M86,72 C93,72 93,82 85,82', '#00000000', `android:strokeColor="${CREAM}" android:strokeWidth="2.6"`), st('M74,62 Q76,58 74,54 M80,62 Q82,58 80,54', '#C9C2B0', 2));
        break;
      case 'cap':
        layers.head.push(p('M26,30 L48,14 L70,30 Z', '#2F3445'), p('M22,30 H74 V34 H22 Z', '#2F3445'), st('M48,30 L62,34', GLOSS, 2.4));
        break;
      case 'beret':
        layers.head.push(ell(48, 24, 24, 10, '#E5533D'), cir(48, 13, 3, '#E5533D'));
        break;
      case 'chef_hat':
        layers.head.push(p('M28,26 C20,10 44,4 48,14 C52,4 76,10 68,26 Z', WHITE), p('M30,26 H66 V36 H30 Z', CREAM));
        break;
      case 'eyepatch':
        layers.over.push(p('M26,51 H44 L42,68 H28 Z', '#20242E'), st('M24,53 L76,44', '#20242E', 2.6));
        break;
      case 'astronaut':
        layers.over.push(cir(48, 61, 33, '#00000000', `android:strokeColor="#BFE9FF" android:strokeWidth="4"`), cir(22, 38, 3, CREAM), cir(74, 38, 3, CREAM));
        break;
      case 'antenna':
        layers.head.push(st('M48,14 V4', '#777777', 3), cir(48, 4, 3.4, RED));
        break;
      case 'knight_helmet':
        layers.head.push(p('M20,44 C18,12 78,12 76,44 L70,44 V22 C62,16 34,16 26,22 V44 Z', '#9AA3B5'), p('M42,20 H54 V44 H42 Z', '#9AA3B5'), cir(48, 22, 3, RED));
        break;
      case 'earmuffs':
        layers.head.push(st('M20,40 C22,14 74,14 76,40', '#C9A7E8', 4), ell(18, 48, 7, 10, '#C9A7E8'), ell(78, 48, 7, 10, '#C9A7E8'));
        break;
      case 'umbrella':
        layers.head.push(p('M12,24 C18,4 78,4 84,24 C74,20 66,20 58,24 C52,20 44,20 38,24 C30,20 20,20 12,24 Z', '#5B5CE2'), st('M48,24 V6', '#3F3FB0', 3), st('M48,24 V34', '#7A5230', 3));
        break;
      case 'sunhat':
        layers.head.push(ell(48, 30, 34, 7, '#F2C14E'), p('M30,30 C30,12 66,12 66,30 Z', '#F2C14E'), p('M30,27 H66 V31 H30 Z', '#FF7B9C'));
        break;
      case 'leaf_crown':
        layers.head.push(leaf(28, 24, 7, 12, '#E5943A'), leaf(68, 24, 7, 12, '#E5943A'), leaf(38, 16, 6, 10, '#C96B2A'), leaf(58, 16, 6, 10, '#C96B2A'), leaf(48, 22, 7, 12, '#FFB31A'));
        break;
      case 'flower':
        layers.head.push(cir(24, 20, 4.6, PINK), cir(16, 16, 4, '#FFA6BE'), cir(31, 15, 4, '#FFA6BE'), cir(24, 11, 4, '#FFA6BE'), cir(24, 20, 2.6, GLOSS));
        break;
      case 'shield':
        layers.front.push(p('M72,68 L88,74 V82 C88,89 80,93 72,95 C64,93 56,89 56,82 V74 Z', '#1CB0F6'), st('M64,81 L70,87 L81,75', CREAM, 2.6));
        break;
      case 'flag':
        layers.front.push(st('M76,64 V92', '#7A5230', 3), p('M76,64 L92,69 L76,75 Z', '#FF5A4A'));
        break;
      case 'pillow':
        layers.back.push(p('M6,74 C4,64 17,62 22,68 C30,64 38,72 32,82 C24,92 8,88 6,74 Z', '#DDF4FF'));
        break;
      case 'controller':
        layers.front.push(p('M62,76 C60,70 74,68 78,72 L88,72 C92,68 96,72 92,80 C90,86 86,92 82,86 L72,82 L68,86 Z', '#2F3445'), cir(72, 78, 2, GREEN), cir(82, 74, 1.6, GLOSS), cir(85, 77, 1.6, PINK));
        break;
      case 'whistle':
        layers.front.push(p('M68,66 H80 V74 H74 V80 H68 Z', GLOSS), cir(71, 70, 2.4, '#2F3445'));
        break;
      case 'camera':
        layers.front.push(p('M62,72 H86 V88 H62 Z', '#2F3445'), p('M68,68 H74 L76,72 H66 Z', '#2F3445'), cir(74, 80, 5.6, '#00000000', `android:strokeColor="${BLUE}" android:strokeWidth="2.4"`), cir(82, 75, 1.4, GLOSS));
        break;
      case 'pencil':
        layers.front.push(p('M72,64 L80,68 L62,90 L54,92 L56,84 Z', GLOSS), p('M72,64 L80,68 L77,72 L69,68 Z', PINK), p('M54,92 L56,84 L62,90 Z', '#3A2A1A'));
        break;
      case 'ice_pack':
        layers.head.push(p('M18,34 C26,26 70,26 78,34 C72,44 24,44 18,34 Z', '#BFE9FF'), snowflake(48, 35, 8, WHITE));
        break;
      case 'diya':
        layers.front.push(p('M64,84 C66,94 86,94 88,84 Z', '#B5652A'), p('M72,84 Q76,74 80,84 Q76,86 72,84 Z', GLOSS), p('M76,72 Q74,78 76,82 Q79,78 76,72 Z', '#FF8A2A'));
        break;
      case 'tika':
        layers.head.push(st('M48,44 V52', '#E5533D', 3.4), p('M45,44 H51 V47 H45 Z', GLOSS));
        break;
      case 'sprout':
        layers.head.push(st('M48,18 V8', '#58A700', 2.6), leaf(48, 12, 7, 7, '#8FE05A'), leaf(41, 10, -7, 7, '#58A700'));
        break;
      default: break;
    }
  }
}

// ---------- Extras ----------
function extras(layers, names) {
  for (const e of names || []) {
    switch (e) {
      case 'sparkle': layers.front.push(star4(84, 18, 6.2, GLOSS), star4(11, 24, 4.6, GLOSS)); break;
      case 'sparkles': layers.front.push(star4(85, 16, 6.4, GLOSS), star4(11, 22, 4.6, GLOSS), star4(80, 8, 3, CREAM)); break;
      case 'gold_stars': layers.front.push(star4(86, 20, 7, GLOSS), star4(10, 30, 5, GLOSS), star5(78, 10, 4, GLOSS)); break;
      case 'star': layers.front.push(star5(84, 16, 6, GLOSS)); break;
      case 'confetti': {
        const cols = [PINK, GLOSS, BLUE, GREEN, '#C9A7E8'];
        [[8, 12, 20], [78, 8, -25], [88, 30, 40], [14, 44, -35], [70, 4, 15], [86, 48, 70]].forEach(([x, y, r], i) => {
          layers.front.push(p(`M${x},${y} l7,0 l0,4 l-7,0 Z`, cols[i % cols.length], `android:rotation="${r}" android:pivotX="${x}" android:pivotY="${y}"`));
        });
        break;
      }
      case 'zzz': layers.front.push(st('M72,14 H82 L72,24 H82', BLUE, 2.8), st('M60,6 H67 L60,13 H67', BLUE, 2.2), st('M84,3 H88 L84,8 H88', BLUE, 1.8)); break;
      case 'sweat': layers.front.push(drop(78, 30, 4.2, 8, BLUE)); break;
      case 'sweats': layers.front.push(drop(78, 28, 4, 8, BLUE), drop(12, 36, 3.6, 7, BLUE)); break;
      case 'tear': layers.front.push(drop(30, 66, 3.8, 8, BLUE)); break;
      case 'heart': layers.front.push(heart(83, 18, 7, PINK)); break;
      case 'hearts': layers.front.push(heart(83, 18, 7, PINK), heart(11, 30, 4.6, PINK), heart(78, 42, 3.6, '#FFA6BE')); break;
      case 'question': layers.front.push(st('M83,10 C83,4 93,4 93,10 C93,14 88,14 88,19', GLOSS, 3.4), cir(88, 24, 2, GLOSS)); break;
      case 'exclaim': layers.front.push(st('M88,8 V20', GLOSS, 4.4), cir(88, 26, 2.4, GLOSS)); break;
      case 'double_exclaim': layers.front.push(st('M85,8 V20 M92,8 V20', GLOSS, 4), cir(85, 26, 2.2, GLOSS), cir(92, 26, 2.2, GLOSS)); break;
      case 'flame_small': layers.front.push(p('M82,44 C78,38 84,34 82,28 C90,32 92,42 86,46 Z', '#FF8A2A')); break;
      case 'flame': layers.front.push(p('M82,44 C74,36 84,30 80,18 C94,24 96,40 86,46 Z', '#FF8A2A'), p('M82,42 C78,38 84,34 82,28 C89,33 89,40 85,43 Z', GLOSS)); break;
      case 'bolt': layers.front.push(bolt(78, 8, 1, GLOSS)); break;
      case 'bolts': layers.front.push(bolt(76, 6, 1, GLOSS), bolt(8, 26, 0.75, GLOSS)); break;
      case 'steam': layers.front.push(st('M8,46 Q12,42 8,38 Q4,34 8,30 M88,46 Q84,42 88,38 Q92,34 88,30', RED, 2.6)); break;
      case 'speedlines': layers.front.push(st('M2,44 H12 M0,54 H10 M3,64 H11', GLOSS, 2.6)); break;
      case 'raincloud': layers.front.push(p('M20,20 C20,10 34,8 38,14 C46,10 54,18 50,26 L20,26 Z', '#9AA3B5'), drop(26, 28, 2.6, 5, BLUE), drop(35, 30, 2.6, 5, BLUE), drop(44, 28, 2.6, 5, BLUE)); break;
      case 'snow': layers.front.push(snowflake(82, 18, 6, BLUE), snowflake(10, 30, 4.6, BLUE), cir(90, 42, 2, WHITE)); break;
      case 'moon': layers.front.push(p('M84,8 C74,10 72,24 84,27 C76,31 66,20 74,10 C76,8 80,7 84,8 Z', GLOSS)); break;
      case 'sun': layers.front.push(cir(84, 16, 8, GLOSS), st('M84,3 V0 M84,29 V32 M71,16 H68 M100,16 H97 M74,6 L72,4 M94,6 L96,4', GLOSS, 2.4)); break;
      case 'leaf': layers.front.push(leaf(82, 18, 7, 10, '#8FE05A'), leaf(10, 30, 5, 8, '#58A700')); break;
      case 'balloons': layers.front.push(p('M78,4 C68,4 66,16 76,22 L74,28 L80,26 L82,28 L82,22 C92,16 88,4 78,4 Z', PINK), st('M78,28 Q76,38 82,46', '#777777', 1.6), p('M90,30 C84,30 83,38 89,41 L88,45 L93,43 L95,45 L95,41 C100,38 96,30 90,30 Z', BLUE)); break;
      case 'target': layers.front.push(cir(84, 22, 10, '#00000000', `android:strokeColor="${RED}" android:strokeWidth="3"`), cir(84, 22, 5, '#00000000', `android:strokeColor="${CREAM}" android:strokeWidth="2.6"`), cir(84, 22, 1.8, RED)); break;
      case 'trophy': layers.front.push(p('M75,6 H93 V16 C93,24 75,24 75,16 Z', GLOSS), st('M75,10 C68,10 68,18 76,18 M93,10 C100,10 100,18 92,18', GLOSS, 2.4), p('M81,22 H87 V28 H81 Z', GLOSS), p('M76,28 H92 V33 H76 Z', '#C99700')); break;
      case 'coins': layers.front.push(cir(82, 22, 8, GLOSS), cir(82, 22, 5.4, '#00000000', `android:strokeColor="#C99700" android:strokeWidth="1.8"`), star4(82, 22, 3.4, '#C99700'), cir(72, 34, 5.4, GLOSS), cir(72, 34, 3, '#C99700')); break;
      case 'music': layers.front.push(st('M82,24 V8 L92,5 V21', GLOSS, 2.8), cir(79, 25, 3.6, GLOSS), cir(89, 22, 3.6, GLOSS)); break;
      case 'ellipsis': layers.front.push(cir(78, 16, 2.4, CREAM), cir(84, 16, 2.4, CREAM), cir(90, 16, 2.4, CREAM)); break;
      case 'laugh': layers.front.push(st('M8,34 Q12,30 8,26 M88,34 Q84,30 88,26', CREAM, 2.4), drop(24, 64, 3, 6, BLUE)); break;
      case 'dash': layers.front.push(st('M2,50 H16 M0,60 H12 M4,70 H14', '#9AA3B5', 2.4, 'android:strokeAlpha="0.8"')); break;
      case 'ice': layers.front.push(snowflake(84, 18, 7, BLUE), snowflake(10, 32, 5, WHITE)); break;
      case 'sprout': layers.front.push(st('M84,32 V20', '#58A700', 2.4), leaf(84, 24, 6, 6, '#8FE05A'), leaf(78, 22, -6, 6, '#58A700')); break;
      case 'flag': layers.front.push(st('M84,4 V34', '#7A5230', 2.6), p('M84,6 L68,12 L84,18 Z', RED)); break;
      case 'bandage': layers.front.push(p('M74,12 L90,24 L86,30 L70,18 Z', '#FFD9A0'), cir(80, 21, 1.4, '#C99A6A'), cir(85, 25, 1.4, '#C99A6A')); break;
      case 'seeds': layers.front.push(leaf(82, 18, 6, 9, '#8FE05A'), st('M82,28 V20', '#58A700', 2)); break;
      case 'static': layers.front.push(st('M4,44 L12,48 L4,52', GLOSS, 2.2), st('M88,44 L80,48 L88,52', GLOSS, 2.2)); break;
      case 'wave': layers.front.push(st('M84,34 C90,30 90,42 84,38 C80,36 82,30 86,28', GLOSS, 3)); break;
      case 'clouds': layers.front.push(p('M14,14 C14,6 26,4 30,10 C36,8 42,14 38,20 L14,20 Z', '#DDF4FF')); break;
      case 'fireworks': layers.front.push(star4(84, 14, 8, PINK), star4(72, 6, 4, GLOSS), star4(92, 28, 4, BLUE), star4(10, 22, 5, GLOSS)); break;
      case 'zap': layers.front.push(bolt(82, 22, 0.8, GLOSS), star4(12, 18, 4, GLOSS)); break;
      case 'horns_play': layers.front.push(p('M76,8 C72,16 74,22 82,24 L82,16 Z', '#E5533D'), p('M92,8 C96,16 94,22 86,24 L86,16 Z', '#E5533D')); break;
      case 'stars': layers.front.push(star4(84, 14, 5.6, GLOSS), star4(70, 6, 3.6, GLOSS), star4(10, 20, 4.4, GLOSS)); break;
      case 'check_badge': layers.front.push(cir(84, 20, 9, '#58A700'), st('M79.5,20 L82.5,23 L88.5,16.5', CREAM, 2.8)); break;
      default: break;
    }
  }
}

/** Render one Loki spec into Android vector XML. */
export function renderLoki(spec) {
  const layers = { back: [], base: [], face: [], over: [], head: [], front: [] };
  const bodyHex = PALETTE[spec.body || 'amber'] || PALETTE.amber;
  baseLayers(layers, bodyHex);
  brows(layers, spec.brows);
  eyes(layers, spec.eyes);
  mouth(layers, spec.mouth);
  accessories(layers, spec.acc, { ...spec, body: spec.body || 'amber' });
  extras(layers, spec.extras);
  // Headwear sits above the base body, and some accessories draw over the face.
  const order = ['back', 'base', 'face', 'over', 'head', 'front'];
  const all = [];
  for (const k of order) all.push(...layers[k]);
  const rot = spec.rot || 0;
  const dy = spec.dy || 0;
  const inner = all.join('\n');
  const body = rot || dy
    ? grp([inner], `android:rotation="${rot}" android:pivotX="48" android:pivotY="64"${dy ? ` android:translateY="${dy}"` : ''}`)
    : inner;
  return `<?xml version="1.0" encoding="utf-8"?>\n` +
    `<!-- Generated Loki expression: ${spec.name}. Do not edit by hand; run scripts/generate-loki-assets.mjs. -->\n` +
    `<vector xmlns:android="http://schemas.android.com/apk/res/android"\n` +
    `    android:width="96dp"\n    android:height="96dp"\n    android:viewportWidth="96"\n    android:viewportHeight="96">\n` +
    `${body}\n</vector>\n`;
}

export { p, st, cir, ell, grp, FACE, CREAM, GREEN, GLOSS, PINK, BLUE, RED, DARK, WHITE, BODY };
