<script setup lang="ts">
defineProps<{
  module: string;
  eyebrow: string;
  context?: string;
}>();
</script>

<template>
  <div class="workspace-shell">
    <header class="workspace-bar">
      <div class="container workspace-inner">
        <div class="workspace-brand">
          <span class="workspace-brand-mark">☁</span>
          <span>
            云枢智学
            <small>{{ eyebrow }}</small>
          </span>
        </div>
        <div class="workspace-context">
          <b>{{ module }}</b>
          <span v-if="context">· {{ context }}</span>
        </div>
        <router-link to="/" class="workspace-home">返回首页</router-link>
      </div>
    </header>

    <main class="container workspace-page">
      <slot />
    </main>
  </div>
</template>

<style scoped>
.workspace-shell {
  min-height: 100vh;
  background: var(--ys-bg);
}
.workspace-bar {
  position: sticky;
  top: 0;
  z-index: 30;
  border-bottom: 1px solid #e9ecf3;
  background: rgba(255, 255, 255, 0.9);
  backdrop-filter: saturate(180%) blur(12px);
}
.workspace-inner {
  min-height: 64px;
  display: flex;
  align-items: center;
  gap: 22px;
}
.workspace-brand {
  display: flex;
  align-items: center;
  gap: 9px;
  flex: 0 0 auto;
  color: var(--ys-text);
  font-size: 15px;
  font-weight: 800;
  letter-spacing: -0.02em;
}
.workspace-brand small {
  display: block;
  color: #b1b7c6;
  font-size: 8px;
  font-weight: 600;
  letter-spacing: 0.12em;
}
.workspace-brand-mark {
  width: 34px;
  height: 34px;
  display: grid;
  place-items: center;
  border-radius: 10px;
  background: linear-gradient(135deg, #eef0ff, #ede9fe);
  color: #6366f1;
  font-size: 16px;
}
.workspace-context {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  color: #9aa1b2;
  font-size: 11.5px;
}
.workspace-context b {
  color: var(--ys-text-2);
  font-size: 13px;
}
.workspace-home {
  margin-left: auto;
  flex: 0 0 auto;
  padding: 7px 12px;
  border: 1px solid #e7eaf2;
  border-radius: 9px;
  background: #fff;
  color: #7b8296;
  font-size: 12px;
  text-decoration: none;
}
.workspace-home:hover {
  border-color: #c7d2fe;
  color: var(--ys-primary);
  background: #fafbff;
}
.workspace-page {
  padding: 26px 0 40px;
}
@media (max-width: 700px) {
  .workspace-inner {
    min-height: auto;
    flex-wrap: wrap;
    gap: 6px 14px;
    padding: 10px 0;
  }
  .workspace-context {
    order: 3;
    width: 100%;
  }
  .workspace-home {
    padding: 6px 10px;
  }
  .workspace-page {
    padding-top: 18px;
  }
}
</style>
