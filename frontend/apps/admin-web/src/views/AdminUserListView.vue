<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import PageContainer from '@/components/PageContainer.vue';
import {
  createAdminUser,
  listAdminUsers,
  listRoles,
  resetAdminUserPassword,
  updateAdminUser,
  updateAdminUserStatus,
  type AdminUser,
  type Role,
} from '@/api';
import { ADMIN_STATUS_LABEL, ROLE_LABEL, dictLabel, formatDateTime } from '@/utils/format';

const loading = ref(false);
const rows = ref<AdminUser[]>([]);
const total = ref(0);
const roles = ref<Role[]>([]);

const filters = reactive({ keyword: '', status: '', role_id: '' });
const query = reactive({ page: 1, page_size: 20 });

const dialogVisible = ref(false);
const dialogMode = ref<'create' | 'edit'>('create');
const saving = ref(false);
const form = reactive({
  id: '',
  username: '',
  display_name: '',
  role_id: '',
  password: '',
});

const passwordVisible = ref(false);
const passwordTarget = ref<AdminUser | null>(null);
const newPassword = ref('');
const resetting = ref(false);

async function load() {
  loading.value = true;
  try {
    const data = await listAdminUsers({
      keyword: filters.keyword || undefined,
      status: filters.status || undefined,
      role_id: filters.role_id || undefined,
      page: query.page,
      page_size: query.page_size,
    });
    rows.value = data.items;
    total.value = data.total;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载后台账号失败');
  } finally {
    loading.value = false;
  }
}

async function loadRoles() {
  try {
    roles.value = await listRoles();
  } catch {
    roles.value = [];
  }
}

function search() {
  query.page = 1;
  void load();
}

function reset() {
  filters.keyword = '';
  filters.status = '';
  filters.role_id = '';
  query.page = 1;
  void load();
}

function onSizeChange() {
  query.page = 1;
  void load();
}

function openCreate() {
  dialogMode.value = 'create';
  Object.assign(form, { id: '', username: '', display_name: '', role_id: '', password: '' });
  dialogVisible.value = true;
}

function openEdit(row: AdminUser) {
  dialogMode.value = 'edit';
  Object.assign(form, {
    id: row.id,
    username: row.username,
    display_name: row.display_name,
    role_id: row.role_id,
    password: '',
  });
  dialogVisible.value = true;
}

async function submit() {
  if (!form.display_name.trim()) {
    ElMessage.warning('请输入显示名');
    return;
  }
  if (!form.role_id) {
    ElMessage.warning('请选择角色');
    return;
  }
  if (dialogMode.value === 'create') {
    if (form.username.trim().length < 4) {
      ElMessage.warning('用户名至少 4 位');
      return;
    }
    if (form.password.length < 8) {
      ElMessage.warning('密码至少 8 位，且需包含字母和数字');
      return;
    }
  }
  saving.value = true;
  try {
    if (dialogMode.value === 'create') {
      await createAdminUser({
        username: form.username.trim(),
        display_name: form.display_name.trim(),
        role_id: form.role_id,
        password: form.password,
      });
    } else {
      await updateAdminUser(form.id, {
        display_name: form.display_name.trim(),
        role_id: form.role_id,
      });
    }
    ElMessage.success('保存成功');
    dialogVisible.value = false;
    await load();
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '保存失败');
  } finally {
    saving.value = false;
  }
}

async function toggleStatus(row: AdminUser) {
  const target = row.status === 'active' ? 'disabled' : 'active';
  const actionText = target === 'disabled' ? '停用' : '启用';
  try {
    await ElMessageBox.confirm(`确定${actionText}账号「${row.username}」吗？`, '提示', { type: 'warning' });
    await updateAdminUserStatus(row.id, target);
    ElMessage.success('操作成功');
    await load();
  } catch (e) {
    if (e === 'cancel' || e === 'close') return;
    ElMessage.error(e instanceof Error ? e.message : '操作失败');
  }
}

function openResetPassword(row: AdminUser) {
  passwordTarget.value = row;
  newPassword.value = '';
  passwordVisible.value = true;
}

async function submitResetPassword() {
  if (!passwordTarget.value) return;
  if (newPassword.value.length < 8) {
    ElMessage.warning('密码至少 8 位，且需包含字母和数字');
    return;
  }
  resetting.value = true;
  try {
    await resetAdminUserPassword(passwordTarget.value.id, newPassword.value);
    ElMessage.success('密码已重置，该账号现有会话已失效');
    passwordVisible.value = false;
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '重置密码失败');
  } finally {
    resetting.value = false;
  }
}

function statusTagType(status: string): 'success' | 'info' {
  return status === 'active' ? 'success' : 'info';
}

onMounted(() => {
  void load();
  void loadRoles();
});
</script>

<template>
  <PageContainer title="后台账号" description="管理后台账号、角色与启停状态（A01）">
    <template #actions>
      <el-button v-permission="'admin_user.manage'" type="primary" @click="openCreate">新增账号</el-button>
    </template>

    <el-card shadow="never">
      <div class="filter-row">
        <el-input
          v-model="filters.keyword"
          placeholder="用户名 / 显示名"
          clearable
          style="width: 200px"
          @keyup.enter="search"
        />
        <el-select v-model="filters.status" placeholder="全部状态" clearable style="width: 140px">
          <el-option label="启用" value="active" />
          <el-option label="停用" value="disabled" />
        </el-select>
        <el-select v-model="filters.role_id" placeholder="全部角色" clearable style="width: 160px">
          <el-option v-for="role in roles" :key="role.id" :label="role.name" :value="role.id" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column prop="username" label="用户名" min-width="130" />
        <el-table-column prop="display_name" label="显示名" min-width="120" />
        <el-table-column label="角色" min-width="120">
          <template #default="{ row }">{{ dictLabel(ROLE_LABEL, row.role_code) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" effect="light">
              {{ dictLabel(ADMIN_STATUS_LABEL, row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="最近登录" width="170">
          <template #default="{ row }">{{ formatDateTime(row.last_login_at) }}</template>
        </el-table-column>
        <el-table-column label="创建时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.created_at) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="primary" @click="openResetPassword(row)">重置密码</el-button>
            <el-button
              link
              :type="row.status === 'active' ? 'danger' : 'success'"
              @click="toggleStatus(row)"
            >
              {{ row.status === 'active' ? '停用' : '启用' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination
          v-model:current-page="query.page"
          v-model:page-size="query.page_size"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          @current-change="load"
          @size-change="onSizeChange"
        />
      </div>
    </el-card>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogMode === 'create' ? '新增后台账号' : '编辑后台账号'"
      width="460px"
    >
      <el-form label-width="90px">
        <el-form-item label="用户名">
          <el-input
            v-model="form.username"
            :disabled="dialogMode === 'edit'"
            placeholder="4—50 位"
          />
        </el-form-item>
        <el-form-item label="显示名">
          <el-input v-model="form.display_name" placeholder="请输入显示名" />
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="form.role_id" placeholder="请选择角色" style="width: 100%">
            <el-option v-for="role in roles" :key="role.id" :label="role.name" :value="role.id" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="dialogMode === 'create'" label="初始密码">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            placeholder="8—32 位，含字母和数字"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="passwordVisible" title="重置密码" width="420px">
      <p class="reset-tip">
        账号：<strong>{{ passwordTarget?.username }}</strong>
      </p>
      <el-input
        v-model="newPassword"
        type="password"
        show-password
        placeholder="新密码（8—32 位，含字母和数字）"
      />
      <template #footer>
        <el-button @click="passwordVisible = false">取消</el-button>
        <el-button type="primary" :loading="resetting" @click="submitResetPassword">确认重置</el-button>
      </template>
    </el-dialog>
  </PageContainer>
</template>

<style scoped>
.filter-row {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
}
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
.reset-tip {
  margin: 0 0 12px;
  color: #606266;
  font-size: 13px;
}
</style>
