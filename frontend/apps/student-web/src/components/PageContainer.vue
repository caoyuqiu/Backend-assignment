<script setup lang="ts">
defineProps<{
  title: string;
  description?: string;
}>();
</script>

<template>
  <div class="container page">
    <header class="page-head">
      <h1>{{ title }}</h1>
      <p v-if="description">{{ description }}</p>
    </header>
    <slot />
  </div>
</template>

<style scoped>
.page {
  padding: 34px 0 8px;
}
.page-head {
  margin-bottom: 20px;
}
.page-head h1 {
  font-size: 26px;
  letter-spacing: -0.02em;
}
.page-head p {
  margin-top: 6px;
  color: var(--ys-muted);
  font-size: 13px;
}
@media (max-width: 560px) {
  .page {
    padding-top: 24px;
  }
  .page-head h1 {
    font-size: 23px;
  }
}
</style>
