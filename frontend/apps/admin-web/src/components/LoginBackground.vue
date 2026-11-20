<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue';

/**
 * 登录页科技风背景：canvas 粒子网络（点 + 近距离连线），纯前端、无第三方依赖。
 */
const canvasRef = ref<HTMLCanvasElement | null>(null);

let raf = 0;
let onResize: (() => void) | null = null;

interface Dot {
  x: number;
  y: number;
  vx: number;
  vy: number;
  r: number;
}

onMounted(() => {
  const canvas = canvasRef.value;
  if (!canvas) return;
  const context = canvas.getContext('2d');
  if (!context) return;

  const dpr = Math.min(window.devicePixelRatio || 1, 2);
  let width = 0;
  let height = 0;
  let dots: Dot[] = [];

  const resize = () => {
    width = canvas.clientWidth;
    height = canvas.clientHeight;
    canvas.width = Math.max(1, Math.floor(width * dpr));
    canvas.height = Math.max(1, Math.floor(height * dpr));
    context.setTransform(dpr, 0, 0, dpr, 0, 0);

    const count = Math.min(100, Math.max(30, Math.floor((width * height) / 16000)));
    dots = Array.from({ length: count }, () => ({
      x: Math.random() * width,
      y: Math.random() * height,
      vx: (Math.random() - 0.5) * 0.35,
      vy: (Math.random() - 0.5) * 0.35,
      r: Math.random() * 1.6 + 0.7,
    }));
  };

  const frame = () => {
    context.clearRect(0, 0, width, height);

    for (const dot of dots) {
      dot.x += dot.vx;
      dot.y += dot.vy;
      if (dot.x < 0 || dot.x > width) dot.vx *= -1;
      if (dot.y < 0 || dot.y > height) dot.vy *= -1;
    }

    const linkDistance = 130;
    for (let i = 0; i < dots.length; i++) {
      for (let j = i + 1; j < dots.length; j++) {
        const a = dots[i];
        const b = dots[j];
        const dx = a.x - b.x;
        const dy = a.y - b.y;
        const dist2 = dx * dx + dy * dy;
        if (dist2 < linkDistance * linkDistance) {
          const alpha = 1 - Math.sqrt(dist2) / linkDistance;
          context.strokeStyle = `rgba(64, 158, 255, ${alpha * 0.32})`;
          context.lineWidth = 1;
          context.beginPath();
          context.moveTo(a.x, a.y);
          context.lineTo(b.x, b.y);
          context.stroke();
        }
      }
    }

    for (const dot of dots) {
      context.beginPath();
      context.fillStyle = 'rgba(105, 177, 255, 0.85)';
      context.arc(dot.x, dot.y, dot.r, 0, Math.PI * 2);
      context.fill();
    }

    raf = requestAnimationFrame(frame);
  };

  resize();
  onResize = () => resize();
  window.addEventListener('resize', onResize);
  frame();
});

onBeforeUnmount(() => {
  cancelAnimationFrame(raf);
  if (onResize) {
    window.removeEventListener('resize', onResize);
  }
});
</script>

<template>
  <canvas ref="canvasRef" class="login-canvas" />
</template>

<style scoped>
.login-canvas {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  display: block;
  pointer-events: none;
}
</style>
