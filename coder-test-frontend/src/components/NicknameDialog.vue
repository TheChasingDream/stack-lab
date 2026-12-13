<template>
  <el-dialog
    :model-value="modelValue"
    title="修改昵称"
    width="360px"
    @update:model-value="$emit('update:modelValue', $event)"
  >
    <el-input
      v-model="nicknameInput"
      maxlength="20"
      show-word-limit
      placeholder="请输入新昵称"
    />
    <template #footer>
      <el-button @click="$emit('update:modelValue', false)">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="submit">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useUserStore } from '../stores/user'

// 该组件由 GlobalNavbar 通过 defineAsyncComponent 按需加载，
// el-dialog / el-input 等依赖只会进入这个异步 chunk，不占首屏体积。
const props = defineProps({
  modelValue: {
    type: Boolean,
    required: true
  },
  initialNickname: {
    type: String,
    default: ''
  }
})

const emit = defineEmits(['update:modelValue'])

const userStore = useUserStore()
const nicknameInput = ref(props.initialNickname)
const submitting = ref(false)

const submit = async () => {
  const nickname = nicknameInput.value.trim()
  if (!nickname) {
    ElMessage.warning('昵称不能为空')
    return
  }
  submitting.value = true
  try {
    await userStore.updateNickname(nickname)
    emit('update:modelValue', false)
  } catch (e) {
    // 错误提示已由 request.js 拦截器统一弹出
  } finally {
    submitting.value = false
  }
}
</script>
