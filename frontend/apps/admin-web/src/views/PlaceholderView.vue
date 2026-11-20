<script setup lang="ts">
import { useRoute } from 'vue-router';
import PageContainer from '@/components/PageContainer.vue';

const route = useRoute();
const title = String(route.meta.title ?? '');
</script>

<template>
  <PageContainer :title="title" description="页面待开发，当前仅完成基础布局">
    <el-card shadow="never" class="empty-card">
      <el-empty :description="`${title} 模块待开发`" />
    </el-card>
  </PageContainer>
</template>

<style scoped>
.empty-card :deep(.el-card__body) {
  min-height: 420px;
  display: flex;
  align-items: center;
  justify-content: center;
}
</style>
