<script setup lang="ts"></script>

<template>
  <router-view />
</template>

<style>
:root {
  --ys-bg: #f5f7fb;
  --ys-surface: #ffffff;
  --ys-text: #141928;
  --ys-text-2: #3d4557;
  --ys-muted: #6b7280;
  --ys-line: #e6e8f0;
  --ys-primary: #4f46e5;
  --ys-primary-2: #7c3aed;
  --ys-primary-soft: #eef0ff;
  --ys-cyan: #0891b2;
  --ys-green: #059669;
  --ys-amber: #d97706;
  --ys-red: #dc2626;
  --ys-radius: 16px;
  --ys-shadow: 0 2px 6px rgba(16, 24, 40, 0.04), 0 12px 32px rgba(16, 24, 40, 0.07);
}

* {
  box-sizing: border-box;
}
html,
body {
  margin: 0;
  padding: 0;
}
body {
  font-family: 'PingFang SC', 'Hiragino Sans GB', 'Microsoft YaHei', 'Noto Sans SC',
    system-ui, -apple-system, sans-serif;
  color: var(--ys-text);
  background: var(--ys-bg);
  font-size: 14px;
  line-height: 1.65;
  -webkit-font-smoothing: antialiased;
}
a {
  color: inherit;
  text-decoration: none;
}
button {
  font-family: inherit;
}
h1,
h2,
h3,
h4 {
  margin: 0;
  line-height: 1.3;
  font-weight: 700;
  letter-spacing: -0.01em;
}
p {
  margin: 0;
}
.container {
  width: min(1180px, calc(100% - 48px));
  margin: 0 auto;
}
@media (max-width: 768px) {
  .container {
    width: calc(100% - 32px);
  }
}
</style>
