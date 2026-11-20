<script setup lang="ts">
import { computed, onMounted, ref, type Component } from 'vue';
import { ElMessage } from 'element-plus';
import {
  ChatDotSquare,
  CircleCheck,
  CircleCheckFilled,
  DataBoard,
  Files,
  FolderOpened,
  Guide,
  Key,
  Management,
  Notebook,
  PieChart,
  Search,
  Stamp,
  Tickets,
  User,
  UserFilled,
} from '@element-plus/icons-vue';
import PageContainer from '@/components/PageContainer.vue';
import { listPermissions, listRoles, updateRolePermissions, type Permission, type Role } from '@/api';

interface PermissionGroup {
  title: string;
  prefixes: string[];
}

interface GroupedPermissions {
  title: string;
  items: Permission[];
}

const GROUPS: PermissionGroup[] = [
  { title: '数据看板', prefixes: ['dashboard.'] },
  { title: '学科与课程', prefixes: ['subject.', 'stage.', 'course.'] },
  { title: '刷题题库', prefixes: ['question.'] },
  { title: '面试题库', prefixes: ['interview_question.'] },
  { title: '知识库', prefixes: ['knowledge_base.'] },
  { title: '学习路线', prefixes: ['learning_route.'] },
  { title: '能力维度', prefixes: ['ability_dimension.', 'dimension_mapping.'] },
  { title: '学员管理', prefixes: ['student.'] },
  { title: '批改复核', prefixes: ['appeal.'] },
  { title: '后台账号与权限', prefixes: ['admin_user.', 'role_permission.'] },
  { title: '操作日志', prefixes: ['operation_log.'] },
];

const GROUP_ICONS: Record<string, Component> = {
  数据看板: DataBoard,
  学科与课程: FolderOpened,
  刷题题库: Notebook,
  面试题库: ChatDotSquare,
  知识库: Files,
  学习路线: Guide,
  能力维度: PieChart,
  学员管理: User,
  批改复核: Stamp,
  后台账号与权限: Key,
  操作日志: Tickets,
};

const ROLE_ICONS: Record<string, Component> = {
  super_admin: UserFilled,
  content_reviewer: Stamp,
  operator: Management,
};

const roles = ref<Role[]>([]);
const permissions = ref<Permission[]>([]);
const currentId = ref('');
const selected = ref<string[]>([]);
const originalCodes = ref<string[]>([]);
const searchKeyword = ref('');
const loading = ref(false);
const saving = ref(false);

const currentRole = computed(() => roles.value.find((role) => role.id === currentId.value) ?? null);
const isSuperAdmin = computed(() => currentRole.value?.code === 'super_admin');

const dirty = computed(() => {
  const current = [...selected.value].sort().join(',');
  const origin = [...originalCodes.value].sort().join(',');
  return current !== origin;
});

const progressPercent = computed(() =>
  permissions.value.length === 0
    ? 0
    : Math.round((selected.value.length / permissions.value.length) * 100),
);

const filteredGroups = computed<GroupedPermissions[]>(() => {
  const keyword = searchKeyword.value.trim().toLowerCase();
  return GROUPS.map((group) => ({
    title: group.title,
    items: permissions.value
      .filter((permission) => group.prefixes.some((prefix) => permission.code.startsWith(prefix)))
      .filter(
        (permission) =>
          !keyword ||
          permission.name.toLowerCase().includes(keyword) ||
          permission.code.toLowerCase().includes(keyword),
      ),
  })).filter((group) => group.items.length > 0);
});

function groupSelectedCount(group: GroupedPermissions): number {
  return group.items.filter((permission) => selected.value.includes(permission.code)).length;
}

function isGroupAllSelected(group: GroupedPermissions): boolean {
  return group.items.length > 0 && groupSelectedCount(group) === group.items.length;
}

function isGroupIndeterminate(group: GroupedPermissions): boolean {
  const count = groupSelectedCount(group);
  return count > 0 && count < group.items.length;
}

function toggleGroup(group: GroupedPermissions, checked: boolean) {
  if (isSuperAdmin.value) return;
  const codes = group.items.map((permission) => permission.code);
  if (checked) {
    selected.value = Array.from(new Set([...selected.value, ...codes]));
  } else {
    selected.value = selected.value.filter((code) => !codes.includes(code));
  }
}

function onGroupChange(group: GroupedPermissions, value: string | number | boolean) {
  toggleGroup(group, Boolean(value));
}

function togglePermission(code: string) {
  if (isSuperAdmin.value) return;
  if (selected.value.includes(code)) {
    selected.value = selected.value.filter((item) => item !== code);
  } else {
    selected.value = [...selected.value, code];
  }
}

async function load() {
  loading.value = true;
  try {
    const [roleList, permissionList] = await Promise.all([listRoles(), listPermissions()]);
    roles.value = roleList;
    permissions.value = permissionList;
    const target = roleList.find((role) => role.id === currentId.value) ?? roleList[0];
    if (target) {
      selectRole(target);
    }
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载角色权限失败');
  } finally {
    loading.value = false;
  }
}

function selectRole(role: Role) {
  currentId.value = role.id;
  selected.value = role.permissions.map((permission) => permission.code);
  originalCodes.value = [...selected.value];
  searchKeyword.value = '';
}

function selectAll() {
  selected.value = permissions.value.map((permission) => permission.code);
}

function clearAll() {
  selected.value = [];
}

async function save() {
  if (!currentRole.value || isSuperAdmin.value) return;
  saving.value = true;
  try {
    const updated = await updateRolePermissions(currentRole.value.id, selected.value);
    const index = roles.value.findIndex((role) => role.id === updated.id);
    if (index >= 0) {
      roles.value[index] = updated;
    }
    selectRole(updated);
    ElMessage.success('权限已保存');
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '保存失败');
  } finally {
    saving.value = false;
  }
}

function roleIcon(code: string): Component {
  return ROLE_ICONS[code] ?? User;
}

function groupIcon(title: string): Component {
  return GROUP_ICONS[title] ?? Key;
}

function tabCount(role: Role): number {
  return role.id === currentId.value ? selected.value.length : role.permissions.length;
}

onMounted(() => {
  void load();
});
</script>

<template>
  <PageContainer title="角色权限" description="3 个内置角色 × 25 个权限点，超级管理员固定全权限（A01）">
    <div v-loading="loading" class="role-page">
      <div class="role-tabs">
        <button
          v-for="role in roles"
          :key="role.id"
          type="button"
          class="role-tab"
          :class="[`role-${role.code}`, { active: role.id === currentId }]"
          @click="selectRole(role)"
        >
          <span class="tab-icon">
            <el-icon :size="18"><component :is="roleIcon(role.code)" /></el-icon>
          </span>
          <span class="tab-meta">
            <span class="tab-name">{{ role.name }}</span>
            <span class="tab-desc">{{ tabCount(role) }} 项权限</span>
          </span>
          <el-icon v-if="role.id === currentId" class="tab-check" :size="16">
            <CircleCheckFilled />
          </el-icon>
        </button>
      </div>

      <el-card shadow="never" class="perm-card">
        <div class="perm-header">
          <div class="perm-heading">
            <div class="perm-title-row">
              <h3>{{ currentRole?.name ?? '权限配置' }}</h3>
              <el-tag size="small" type="info" effect="plain">内置角色</el-tag>
              <el-tag v-if="dirty && !isSuperAdmin" size="small" type="warning" effect="light">
                有未保存修改
              </el-tag>
            </div>
            <p>{{ currentRole?.description }}</p>
          </div>
          <div v-if="!isSuperAdmin" class="perm-actions">
            <el-button @click="selectAll">全选</el-button>
            <el-button @click="clearAll">清空</el-button>
            <el-button type="primary" :loading="saving" :disabled="!dirty" @click="save">
              保存权限
            </el-button>
          </div>
        </div>

        <el-alert
          v-if="isSuperAdmin"
          title="超级管理员固定拥有全部 25 项权限，不可调整"
          type="info"
          :closable="false"
          show-icon
          class="mb"
        />

        <div class="toolbar">
          <div class="progress-wrap">
            <span class="progress-text">已选 {{ selected.length }} / {{ permissions.length }}</span>
            <el-progress
              :percentage="progressPercent"
              :stroke-width="8"
              :show-text="false"
              :color="isSuperAdmin ? '#00b578' : '#1677ff'"
              class="progress-bar"
            />
          </div>
          <el-input
            v-model="searchKeyword"
            placeholder="搜索权限名称或编码"
            clearable
            :prefix-icon="Search"
            style="width: 260px"
          />
        </div>

        <div class="group-columns">
          <div v-for="group in filteredGroups" :key="group.title" class="perm-group">
            <div class="group-head">
              <div class="group-title">
                <span class="group-icon">
                  <el-icon :size="15"><component :is="groupIcon(group.title)" /></el-icon>
                </span>
                <span>{{ group.title }}</span>
                <span class="group-count">{{ groupSelectedCount(group) }}/{{ group.items.length }}</span>
              </div>
              <el-checkbox
                v-if="!isSuperAdmin"
                :model-value="isGroupAllSelected(group)"
                :indeterminate="isGroupIndeterminate(group)"
                @change="onGroupChange(group, $event)"
              >
                全选
              </el-checkbox>
            </div>

            <div class="perm-grid">
              <div
                v-for="permission in group.items"
                :key="permission.code"
                class="perm-tile"
                :class="{ active: selected.includes(permission.code), disabled: isSuperAdmin }"
                @click="togglePermission(permission.code)"
              >
                <el-icon class="tile-check" :size="16">
                  <CircleCheckFilled v-if="selected.includes(permission.code)" />
                  <CircleCheck v-else />
                </el-icon>
                <div class="tile-body">
                  <div class="tile-name">{{ permission.name }}</div>
                  <div class="tile-code">{{ permission.code }}</div>
                </div>
              </div>
            </div>
          </div>
        </div>
        <el-empty v-if="filteredGroups.length === 0" description="没有匹配的权限点" />
      </el-card>
    </div>
  </PageContainer>
</template>

<style scoped>
.role-page {
  max-width: 1100px;
  margin: 0 auto;
}
.role-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 16px;
}
.role-tab {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 200px;
  padding: 10px 16px;
  border-radius: 12px;
  border: 1px solid #ebeef5;
  background: #fff;
  cursor: pointer;
  text-align: left;
  font-family: inherit;
  transition: all 0.18s ease;
}
.role-tab:hover {
  border-color: #b3d8ff;
  box-shadow: 0 4px 14px rgba(22, 119, 255, 0.08);
}
.role-tab.active {
  border-color: #1677ff;
  background: linear-gradient(135deg, #1677ff, #409eff);
  box-shadow: 0 8px 20px rgba(22, 119, 255, 0.28);
}
.tab-icon {
  flex: 0 0 32px;
  width: 32px;
  height: 32px;
  border-radius: 9px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(22, 119, 255, 0.1);
  color: #1677ff;
}
.role-content_reviewer .tab-icon {
  background: rgba(124, 77, 255, 0.1);
  color: #7c4dff;
}
.role-operator .tab-icon {
  background: rgba(0, 181, 120, 0.1);
  color: #00b578;
}
.role-tab.active .tab-icon {
  background: rgba(255, 255, 255, 0.22);
  color: #fff;
}
.tab-meta {
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.tab-name {
  font-size: 14px;
  font-weight: 600;
  color: #1f2329;
  line-height: 1.3;
}
.tab-desc {
  font-size: 12px;
  color: #909399;
}
.role-tab.active .tab-name {
  color: #fff;
}
.role-tab.active .tab-desc {
  color: rgba(255, 255, 255, 0.82);
}
.tab-check {
  margin-left: auto;
  color: #fff;
}
.perm-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 14px;
  border-bottom: 1px solid #f0f2f5;
}
.perm-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}
.perm-title-row h3 {
  margin: 0;
  font-size: 17px;
  color: #1f2329;
}
.perm-heading p {
  margin: 6px 0 0;
  font-size: 13px;
  color: #909399;
}
.perm-actions {
  display: flex;
  gap: 8px;
  flex-shrink: 0;
}
.mb {
  margin-top: 14px;
}
.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin: 16px 0;
}
.progress-wrap {
  display: flex;
  align-items: center;
  gap: 12px;
  flex: 1;
  min-width: 0;
}
.progress-text {
  font-size: 13px;
  font-weight: 600;
  color: #1f2329;
  flex-shrink: 0;
}
.progress-bar {
  flex: 1;
  max-width: 360px;
}
.group-columns {
  columns: 2;
  column-gap: 16px;
}
.perm-group {
  break-inside: avoid;
  margin: 0 0 16px;
  padding: 14px;
  border-radius: 12px;
  border: 1px solid #f0f2f5;
  background: #fafbfc;
}
.group-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}
.group-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: 600;
  color: #1f2329;
  font-size: 13.5px;
}
.group-icon {
  width: 24px;
  height: 24px;
  border-radius: 7px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #1677ff;
  background: #e8f3ff;
}
.group-count {
  font-size: 11px;
  font-weight: 400;
  color: #909399;
  background: #f0f2f5;
  border-radius: 10px;
  padding: 1px 7px;
}
.perm-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(200px, 1fr));
  gap: 8px;
}
.perm-tile {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  border-radius: 9px;
  border: 1px solid #ebeef5;
  background: #fff;
  cursor: pointer;
  transition: all 0.15s ease;
}
.perm-tile:hover {
  border-color: #b3d8ff;
  box-shadow: 0 2px 8px rgba(22, 119, 255, 0.08);
}
.perm-tile.active {
  border-color: #1677ff;
  background: #f0f7ff;
  box-shadow: 0 2px 8px rgba(22, 119, 255, 0.1);
}
.perm-tile.disabled {
  cursor: not-allowed;
  opacity: 0.92;
}
.tile-check {
  color: #c0c4cc;
  flex-shrink: 0;
}
.perm-tile.active .tile-check {
  color: #1677ff;
}
.tile-body {
  min-width: 0;
}
.tile-name {
  font-size: 12.5px;
  color: #303133;
  line-height: 1.3;
}
.tile-code {
  margin-top: 1px;
  font-size: 10.5px;
  color: #a8abb2;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
@media (max-width: 1024px) {
  .perm-header {
    flex-direction: column;
  }
  .toolbar {
    flex-direction: column;
    align-items: stretch;
  }
  .group-columns {
    columns: 1;
  }
}
</style>
