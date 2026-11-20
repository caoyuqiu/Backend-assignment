<script setup lang="ts"></script>

<template>
  <div class="not-found">
    <h1>404</h1>
    <p>页面不存在</p>
    <router-link to="/"><el-button type="primary">返回首页</el-button></router-link>
  </div>
</template>

<style scoped>
.not-found {
  min-height: 60vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
}
.not-found h1 {
  font-size: 56px;
  margin: 0;
  color: #c0c4cc;
}
.not-found p {
  color: #909399;
}
</style>
