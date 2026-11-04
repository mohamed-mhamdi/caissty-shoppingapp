const section = document.querySelector('.hero-film');
const stage = section.querySelector('.film-stage');
const canvas = stage.querySelector('canvas');
const captions = [...stage.querySelectorAll('.film-caption')];
const skip = stage.querySelector('.film-skip');
const indicator = stage.querySelector('.film-progress');
const cues = [
  [0, 'opening'],
  [90, 'counter'],
  [210, 'offline'],
  [345, 'stock'],
  [471, 'final'],
];
const context = canvas.getContext('2d');
const playback = matchMedia('(prefers-reduced-motion: no-preference)');
const sheets = new Map();
const lastFrame = 476;
const framesPerSheet = 12;
let pending = false;
let rendered = -1;

function loadSheet(index) {
  if (sheets.has(index)) return;
  const image = new Image();
  sheets.set(index, image);
  image.onload = schedule;
  image.src = `/hero-film/${String(index).padStart(2, '0')}.webp`;
}

function showCue(name) {
  if (stage.dataset.scene === name) return;
  for (const caption of captions) {
    const active = caption.dataset.cue === name;
    if (!active && caption.contains(document.activeElement)) skip.focus({ preventScroll: true });
    caption.inert = !active;
    caption.setAttribute('aria-hidden', String(!active));
  }
  stage.dataset.scene = name;
}

function update() {
  pending = false;
  if (!section.classList.contains('is-scrubbing') || !section.getClientRects().length) return;

  const distance = section.offsetHeight - stage.offsetHeight;
  const progress = Math.max(0, Math.min(1, (72 - section.getBoundingClientRect().top) / distance));
  const frame = Math.round(Math.min(1, progress / .83) * lastFrame);
  indicator.value = progress;
  const index = Math.floor(frame / framesPerSheet);

  for (const cached of sheets.keys()) {
    if (Math.abs(cached - index) > 2) sheets.delete(cached);
  }
  loadSheet(index);
  for (const neighbor of [index + 1, index - 1, index + 2, index - 2]) {
    if (neighbor >= 0 && neighbor <= Math.floor(lastFrame / framesPerSheet)) loadSheet(neighbor);
  }

  const image = sheets.get(index);
  if (frame === rendered || !image.naturalWidth) return;
  const tile = frame % framesPerSheet;
  const { width, height } = canvas;
  context.drawImage(image, (tile % 4) * width, Math.floor(tile / 4) * height,
    width, height, 0, 0, width, height);
  showCue(cues.findLast(([start]) => frame >= start)[1]);
  rendered = frame;
  canvas.hidden = false;
}

function schedule() {
  if (pending) return;
  pending = true;
  requestAnimationFrame(update);
}

function syncPlayback() {
  const enabled = context && playback.matches && stage.offsetHeight + 72 <= innerHeight + 1;
  section.classList.toggle('is-scrubbing', Boolean(enabled));
  if (!enabled) {
    showCue('final');
    rendered = -1;
    canvas.hidden = true;
  }
  schedule();
}

playback.addEventListener('change', syncPlayback);
window.addEventListener('scroll', schedule, { passive: true });
window.addEventListener('resize', syncPlayback);
new ResizeObserver(syncPlayback).observe(stage);
syncPlayback();
