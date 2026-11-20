<script setup lang="ts">
import { onMounted } from 'vue';
import HomeView from '@/views/HomeView.vue';
import HomeDashboardView from '@/views/HomeDashboardView.vue';
import { useAuthStore } from '@/stores/auth';

const auth = useAuthStore();

onMounted(() => {
  void auth.ensureSession();
});
</script>

<template>
  <div v-if="!auth.loaded" class="home-entry-loading">
    <div class="container">
      <el-skeleton :rows="8" animated />
    </div>
  </div>
  <HomeDashboardView v-else-if="auth.isLoggedIn" />
  <HomeView v-else />
</template>

<style scoped>
.home-entry-loading {
  padding: 48px 0;
}
</style>
