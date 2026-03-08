<template>
  <el-card>
    <template #header>
      <span>用户列表</span>
      <el-tag v-if="!isSuper" type="info" size="small" style="float: right;">仅超管可编辑</el-tag>
    </template>

    <el-table :data="users" size="small">
      <el-table-column prop="id" label="ID" width="60"/>
      <el-table-column prop="name" label="账号"/>
      <el-table-column prop="role" label="角色">
        <template #default="{ row }">
          <el-select
            v-if="isSuper"
            v-model="row.role"
            size="mini"
            @change="changeRole(row.id, $event)"
          >
            <el-option label="超管" value="super"/>
            <el-option label="普通用户" value="user"/>
          </el-select>
          <span v-else>{{ row.role === 'super' ? '超管' : '普通用户' }}</span>
        </template>
      </el-table-column>
    </el-table>
  </el-card>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import api from '@/utils/api'

const users = ref([])

const isSuper = computed(() => {
  try {
    return JSON.parse(localStorage.token || '{}').role === 'super'
  } catch {
    return false
  }
})

async function loadUsers() {
  users.value = await api.get('/users')
}

async function changeRole(id, newRole) {
  await api.put(`/users/${id}`, { role: newRole })
  ElMessage.success('角色已更新')
}

onMounted(loadUsers)
</script>