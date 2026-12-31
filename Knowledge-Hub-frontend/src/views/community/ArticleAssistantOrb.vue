<template>
  <span class="assistant-orb" aria-hidden="true">
    <span class="orb-shadow"></span>
    <span class="orb-body">
      <span class="orb-face"><span></span><span></span></span>
    </span>
  </span>
</template>

<style scoped>
.assistant-orb {
  --orb-cycle: 4.5s;
  position: relative;
  display: block;
  width: var(--orb-size, 52px);
  height: calc(var(--orb-size, 52px) + 13px);
  pointer-events: none;
}

.orb-body {
  position: absolute;
  inset: 0 0 auto;
  display: grid;
  aspect-ratio: 1;
  place-items: center;
  overflow: hidden;
  border: 1px solid #c4cdf6;
  border-radius: 49% 51% 46% 54% / 48% 48% 52% 52%;
  background:
    radial-gradient(ellipse at 28% 21%, #fff 0%, #fff6ffd9 10%, transparent 42%),
    radial-gradient(ellipse at 74% 83%, #c1f2fad9 5%, transparent 56%),
    linear-gradient(142deg, #eee4ff 0%, #b6bdf5 46%, #9cacec 76%, #b7d5f6 100%);
  box-shadow: inset 0 0 0 2px #ffffff75, inset 0 -4px 8px #7d89c933, 0 2px 8px #788bc92b;
  animation: orb-hop var(--orb-cycle) ease-in-out infinite;
}

.orb-body::after {
  position: absolute;
  inset: auto 12% 12% 13%;
  height: 20%;
  border-block-end: 1px solid #fffdfde6;
  border-radius: 50%;
  transform: rotate(-12deg);
  content: '';
}

.orb-face {
  display: flex;
  gap: calc(var(--orb-size, 52px) * 0.12);
  margin-block-start: 3px;
  animation: orb-blink var(--orb-cycle) ease-in-out infinite;
}

.orb-face > span {
  width: calc(var(--orb-size, 52px) * 0.095);
  height: calc(var(--orb-size, 52px) * 0.19);
  border-radius: 999px;
  background: #fff;
  box-shadow: 0 0 0 1px #7d87c161, 0 0 6px #f5f1ffd9;
}

.orb-shadow {
  position: absolute;
  inset: auto 13% 0;
  height: 12px;
  border-radius: 50%;
  background: radial-gradient(ellipse, #879ad85c 8%, #b2c4ed4d 38%, transparent 72%);
  animation: orb-shadow var(--orb-cycle) ease-in-out infinite;
}

@keyframes orb-hop {
  0%, 25%, 100% { transform: translateY(0); }
  10% { transform: translateY(-7px); }
  19% { transform: translateY(1px) scale(1.035, 0.965); }
}

@keyframes orb-shadow {
  0%, 25%, 100% { opacity: 1; transform: scaleX(1); }
  10% { opacity: 0.55; transform: scaleX(0.8); }
}

@keyframes orb-blink {
  0%, 20%, 24%, 100% { transform: scaleY(1); }
  22% { transform: scaleY(0.12); }
}

@media (prefers-reduced-motion: reduce) {
  .orb-body,
  .orb-face,
  .orb-shadow {
    animation: none;
  }
}
</style>
