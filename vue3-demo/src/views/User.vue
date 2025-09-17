<template>
  <el-card>
    <template #header>用户列表</template>
    <el-table :data="users" size="small">
      <el-table-column prop="id" label="ID" width="60"/>
      <el-table-column prop="name" label="账号"/>
      <el-table-column prop="role" label="角色"/>
    </el-table>
  </el-card>
</template>

<script setup>
import { users } from '../mock/index.js'
</script>