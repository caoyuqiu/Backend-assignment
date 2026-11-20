<script setup lang="ts">
import { computed } from 'vue';
import { useRoute } from 'vue-router';

const route = useRoute();
const title = computed(() => String(route.meta.title ?? '功能模块'));
const description = computed(() =>
  String(route.meta.description ?? '该模块将在后续迭代中开放，敬请期待。'),
);
</script>

<template>
  <div class="container placeholder-page">
    <div class="placeholder-card">
      <div class="placeholder-icon">🚧</div>
      <span class="eyebrow">COMING SOON</span>
      <h1>{{ title }}</h1>
      <p>{{ description }}</p>
      <el-empty :image-size="96" description="页面正在开发中，当前仅完成基础布局" />
      <router-link to="/">
        <el-button type="primary" plain>返回首页</el-button>
      </router-link>
    </div>
  </div>
</template>

<style scoped>
.placeholder-page {
  padding: 56px 0 20px;
}
.placeholder-card {
  max-width: 720px;
  margin: 0 auto;
  padding: 48px 40px 42px;
  text-align: center;
  border: 1px solid #e9ecf3;
  border-radius: 20px;
  background: #fff;
  box-shadow: 0 10px 32px rgba(31, 45, 61, 0.06);
}
.placeholder-icon {
  width: 64px;
  height: 64px;
  display: grid;
  place-items: center;
  margin: 0 auto 14px;
  border-radius: 18px;
  background: var(--ys-primary-soft);
  font-size: 28px;
}
.eyebrow {
  color: var(--ys-primary);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.12em;
}
.placeholder-card h1 {
  margin-top: 10px;
  font-size: 26px;
  letter-spacing: -0.02em;
}
.placeholder-card p {
  max-width: 480px;
  margin: 10px auto 0;
  color: var(--ys-muted);
  font-size: 13px;
  line-height: 1.8;
}
.placeholder-card :deep(.el-empty) {
  padding: 18px 0 10px;
}
@media (max-width: 560px) {
  .placeholder-page {
    padding-top: 32px;
  }
  .placeholder-card {
    padding: 34px 22px 30px;
  }
}
</style>
