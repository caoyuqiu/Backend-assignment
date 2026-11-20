<script setup lang="ts">
/**
 * 通用页面容器：统一的页头（标题/描述/操作区）+ 内容区。
 * 后续各业务页面复用此容器，保证视觉与留白一致。
 */
defineProps<{
  title: string;
  description?: string;
}>();
</script>

<template>
  <div class="page-container">
    <div class="page-header">
      <div class="page-heading">
        <h2 class="page-title">{{ title }}</h2>
        <p v-if="description" class="page-desc">{{ description }}</p>
      </div>
      <div class="page-actions">
        <slot name="actions" />
      </div>
    </div>
    <div class="page-body">
      <slot />
    </div>
  </div>
</template>

<style scoped>
.page-container {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.page-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}
.page-title {
  margin: 0;
  font-size: 18px;
  font-weight: 600;
  color: #1f2329;
}
.page-desc {
  margin: 6px 0 0;
  font-size: 13px;
  color: #909399;
}
.page-actions {
  display: flex;
  gap: 8px;
  flex-shrink: 0;
}
.page-body {
  min-height: 0;
}
</style>
