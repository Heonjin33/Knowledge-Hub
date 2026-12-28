<script setup lang="ts">
import { computed, h, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import dayjs from 'dayjs'
import { Input, message, Modal } from 'ant-design-vue'
import {
  DeleteOutlined,
  EditOutlined,
  EyeOutlined,
  PlusOutlined,
  SearchOutlined,
  TeamOutlined,
  UserDeleteOutlined,
  UserSwitchOutlined
} from '@ant-design/icons-vue'
import { useUserStore } from '@/stores'
import {
  cancelAssistant,
  createClassroom,
  deleteClassroom,
  disableClassroom,
  enableClassroom,
  exitClassroom,
  getClassStudents,
  getClassroomByCode,
  getClassroomDetail,
  getCreatedClassrooms,
  getJoinedClassrooms,
  joinClassroom,
  removeStudent,
  setAssistant,
  updateClassroom,
  updateMyClassRemark,
  updateTeacherRemark
} from '@/api'
import type { ClassMemberVO, ClassroomCreateRequest, ClassroomVO } from '@/types'

interface ClassroomFormState {
  classId?: string
  name: string
  description: string
  coverUrl: string
  maxStudentCount?: number
  joinEnabled: boolean
  joinPassword: string
  joinExpireTime?: string
}

const PAGE_SIZE = 8

const userStore = useUserStore()
const router = useRouter()
const activeTab = ref(userStore.isTeacher ? 'created' : 'joined')
const loading = ref(false)
const createdLoading = ref(false)
const joinedLoading = ref(false)
const studentLoading = ref(false)
const submitLoading = ref(false)
const joinLoading = ref(false)
const createModalOpen = ref(false)
const editModalOpen = ref(false)
const studentsModalOpen = ref(false)
const detailDrawerOpen = ref(false)
const detailLoading = ref(false)
const currentClassroom = ref<ClassroomVO | null>(null)
const searchedClassroom = ref<ClassroomVO | null>(null)
const createdClassrooms = ref<ClassroomVO[]>([])
const joinedClassrooms = ref<ClassroomVO[]>([])
const students = ref<ClassMemberVO[]>([])
const createdPage = reactive({ current: 1, total: 0 })
const joinedPage = reactive({ current: 1, total: 0 })
const studentPage = reactive({ current: 1, total: 0 })

const classroomForm = reactive<ClassroomFormState>({
  name: '',
  description: '',
  coverUrl: '',
  maxStudentCount: undefined,
  joinEnabled: true,
  joinPassword: '',
  joinExpireTime: undefined
})

const joinForm = reactive({
  code: '',
  joinPassword: ''
})

const remarkForm = reactive({
  classId: '',
  userId: '',
  remark: ''
})

const isTeacher = computed(() => userStore.isTeacher)

const createdColumns = [
  { title: '班级', key: 'classroom' },
  { title: '班级码', dataIndex: 'code', key: 'code', width: 120 },
  { title: '学生数', key: 'studentCount', width: 110 },
  { title: '状态', key: 'status', width: 100 },
  { title: '加入设置', key: 'join', width: 180 },
  { title: '操作', key: 'action', width: 260 }
]

const joinedColumns = [
  { title: '班级', key: 'classroom' },
  { title: '老师', key: 'teacher', width: 140 },
  { title: '我的身份', key: 'memberRole', width: 110 },
  { title: '备注', key: 'remark' },
  { title: '操作', key: 'action', width: 210 }
]

const studentColumns = [
  { title: '学生', key: 'student' },
  { title: '身份', key: 'memberRole', width: 110 },
  { title: '备注', key: 'remark' },
  { title: '加入时间', key: 'joinTime', width: 170 },
  { title: '操作', key: 'action', width: 260 }
]

onMounted(async () => {
  loading.value = true
  try {
    await userStore.fetchLoginUser()
    activeTab.value = userStore.isTeacher ? 'created' : 'joined'
    await Promise.all([
      userStore.isTeacher ? loadCreatedClassrooms() : Promise.resolve(),
      loadJoinedClassrooms()
    ])
  } finally {
    loading.value = false
  }
})

async function loadCreatedClassrooms(pageNum = createdPage.current) {
  if (!isTeacher.value) return
  createdLoading.value = true
  try {
    const res = await getCreatedClassrooms({ pageNum, pageSize: PAGE_SIZE })
    createdClassrooms.value = res.data.data.records || []
    createdPage.current = Number(res.data.data.current || pageNum)
    createdPage.total = Number(res.data.data.total || 0)
  } catch (error) {
    message.error(error instanceof Error ? error.message : '加载创建的班级失败')
  } finally {
    createdLoading.value = false
  }
}

async function loadJoinedClassrooms(pageNum = joinedPage.current) {
  joinedLoading.value = true
  try {
    const res = await getJoinedClassrooms({ pageNum, pageSize: PAGE_SIZE })
    joinedClassrooms.value = res.data.data.records || []
    joinedPage.current = Number(res.data.data.current || pageNum)
    joinedPage.total = Number(res.data.data.total || 0)
  } catch (error) {
    message.error(error instanceof Error ? error.message : '加载加入的班级失败')
  } finally {
    joinedLoading.value = false
  }
}

async function loadStudents(classroom: ClassroomVO, pageNum = studentPage.current) {
  currentClassroom.value = classroom
  studentLoading.value = true
  try {
    const res = await getClassStudents(classroom.id, { pageNum, pageSize: 8 })
    students.value = res.data.data.records || []
    studentPage.current = Number(res.data.data.current || pageNum)
    studentPage.total = Number(res.data.data.total || 0)
    studentsModalOpen.value = true
  } catch (error) {
    message.error(error instanceof Error ? error.message : '加载学生列表失败')
  } finally {
    studentLoading.value = false
  }
}

function handleCreatedTableChange(pagination: { current?: number }) {
  void loadCreatedClassrooms(pagination.current || 1)
}

function handleJoinedTableChange(pagination: { current?: number }) {
  void loadJoinedClassrooms(pagination.current || 1)
}

function handleStudentTableChange(pagination: { current?: number }) {
  if (currentClassroom.value) {
    void loadStudents(currentClassroom.value, pagination.current || 1)
  }
}

function resetClassroomForm() {
  classroomForm.classId = undefined
  classroomForm.name = ''
  classroomForm.description = ''
  classroomForm.coverUrl = ''
  classroomForm.maxStudentCount = undefined
  classroomForm.joinEnabled = true
  classroomForm.joinPassword = ''
  classroomForm.joinExpireTime = undefined
}

function openCreateModal() {
  resetClassroomForm()
  createModalOpen.value = true
}

function openEditModal(record: ClassroomVO) {
  classroomForm.classId = record.id
  classroomForm.name = record.name
  classroomForm.description = record.description || ''
  classroomForm.coverUrl = record.coverUrl || ''
  classroomForm.maxStudentCount = record.maxStudentCount ?? undefined
  classroomForm.joinEnabled = record.joinEnabled === 1
  classroomForm.joinPassword = record.joinPassword || ''
  classroomForm.joinExpireTime = record.joinExpireTime || undefined
  editModalOpen.value = true
}

function toPayload(): ClassroomCreateRequest {
  return {
    name: classroomForm.name.trim(),
    description: classroomForm.description.trim(),
    coverUrl: classroomForm.coverUrl.trim(),
    maxStudentCount: classroomForm.maxStudentCount || null,
    joinEnabled: classroomForm.joinEnabled ? 1 : 0,
    joinPassword: classroomForm.joinPassword.trim(),
    joinExpireTime: classroomForm.joinExpireTime || null
  }
}

async function handleCreateClassroom() {
  if (!classroomForm.name.trim()) {
    message.warning('请输入班级名称')
    return
  }
  if (!/^[A-Za-z0-9]{6}$/.test(classroomForm.joinPassword.trim())) {
    message.warning('加入密码必须是 6 位数字或字母')
    return
  }
  submitLoading.value = true
  try {
    const res = await createClassroom(toPayload())
    createModalOpen.value = false
    await loadCreatedClassrooms(1)
    await loadJoinedClassrooms(1)
    Modal.success({
      title: '班级创建成功',
      content: `班级码：${res.data.data.code}，加入密码：${res.data.data.joinPassword}`
    })
  } catch (error) {
    message.error(error instanceof Error ? error.message : '创建班级失败')
  } finally {
    submitLoading.value = false
  }
}

async function handleUpdateClassroom() {
  if (!classroomForm.classId || !classroomForm.name.trim()) {
    message.warning('请输入班级名称')
    return
  }
  if (classroomForm.joinPassword.trim() && !/^[A-Za-z0-9]{6}$/.test(classroomForm.joinPassword.trim())) {
    message.warning('加入密码必须是 6 位数字或字母')
    return
  }
  submitLoading.value = true
  try {
    await updateClassroom({
      ...toPayload(),
      classId: classroomForm.classId,
      updateJoinExpireTime: true
    })
    editModalOpen.value = false
    await loadCreatedClassrooms()
    message.success('班级信息已更新')
  } catch (error) {
    message.error(error instanceof Error ? error.message : '更新班级失败')
  } finally {
    submitLoading.value = false
  }
}

async function handleSearchClassroom() {
  if (joinLoading.value) return
  const code = joinForm.code.trim()
  if (!code) {
    message.warning('请输入班级码')
    return
  }
  joinLoading.value = true
  try {
    const res = await getClassroomByCode(code)
    searchedClassroom.value = res.data.data
  } catch (error) {
    searchedClassroom.value = null
    message.error(error instanceof Error ? error.message : '未找到班级')
  } finally {
    joinLoading.value = false
  }
}

async function handleJoinClassroom(joinPassword: string) {
  const code = searchedClassroom.value?.code || joinForm.code.trim()
  if (!code || !joinPassword.trim()) {
    message.warning('请输入班级码和加入密码')
    return
  }
  joinLoading.value = true
  try {
    await joinClassroom({
      code,
      joinPassword: joinPassword.trim()
    })
    message.success('已加入班级')
    searchedClassroom.value = null
    joinForm.joinPassword = ''
    await loadJoinedClassrooms(1)
    if (isTeacher.value) {
      activeTab.value = 'joined'
    }
  } catch (error) {
    message.error(error instanceof Error ? error.message : '加入班级失败')
  } finally {
    joinLoading.value = false
  }
}

function openJoinPasswordModal() {
  if (!searchedClassroom.value) {
    message.warning('请先查询班级')
    return
  }
  const passwordState = { value: '' }
  Modal.confirm({
    title: '请输入加入班级密码',
    content: () =>
      h(Input.Password, {
        value: passwordState.value,
        maxlength: 6,
        placeholder: '请输入 6 位加入密码',
        autofocus: true,
        'onUpdate:value': (value: string) => {
          passwordState.value = value
        }
      }),
    okText: '加入',
    cancelText: '取消',
    async onOk() {
      if (!passwordState.value.trim()) {
        message.warning('请输入加入班级密码')
        return Promise.reject()
      }
      await handleJoinClassroom(passwordState.value)
    }
  })
}

async function showDetail(classroom: ClassroomVO) {
  detailDrawerOpen.value = true
  detailLoading.value = true
  currentClassroom.value = classroom
  try {
    const res = await getClassroomDetail(classroom.id)
    currentClassroom.value = res.data.data
  } catch (error) {
    message.error(error instanceof Error ? error.message : '加载班级详情失败')
  } finally {
    detailLoading.value = false
  }
}

void showDetail

function enterClassroom(classroom: ClassroomVO) {
  void router.push(`/classroom/${classroom.id}`)
}

function confirmStatusChange(record: ClassroomVO) {
  const disabled = record.status === 0
  Modal.confirm({
    title: disabled ? '启用班级' : '停用班级',
    content: disabled ? '启用后成员可以继续使用该班级。' : '停用后班级仍保留，但成员暂不可用。',
    okText: disabled ? '启用' : '停用',
    cancelText: '取消',
    async onOk() {
      if (disabled) {
        await enableClassroom(record.id)
      } else {
        await disableClassroom(record.id)
      }
      await loadCreatedClassrooms()
      message.success(disabled ? '班级已启用' : '班级已停用')
    }
  })
}

function confirmDelete(record: ClassroomVO) {
  Modal.confirm({
    title: '删除班级',
    content: `确定删除“${record.name}”吗？删除后班级将不可见。`,
    okType: 'danger',
    okText: '删除',
    cancelText: '取消',
    async onOk() {
      await deleteClassroom(record.id)
      await loadCreatedClassrooms(1)
      message.success('班级已删除')
    }
  })
}

function confirmExit(record: ClassroomVO) {
  Modal.confirm({
    title: '退出班级',
    content: `确定退出“${record.name}”吗？之后可用班级码和密码重新加入。`,
    okText: '退出',
    okType: 'danger',
    cancelText: '取消',
    async onOk() {
      await exitClassroom(record.id)
      await loadJoinedClassrooms(1)
      message.success('已退出班级')
    }
  })
}

function editMyRemark(record: ClassroomVO) {
  remarkForm.classId = record.id
  remarkForm.userId = ''
  remarkForm.remark = record.remark || ''
  Modal.confirm({
    title: '修改我的备注',
    content: () =>
      h(Input.TextArea, {
        value: remarkForm.remark,
        maxlength: 255,
        showCount: true,
        rows: 4,
        'onUpdate:value': (value: string) => {
          remarkForm.remark = value
        }
      }),
    okText: '保存',
    cancelText: '取消',
    async onOk() {
      await updateMyClassRemark({ classId: remarkForm.classId, remark: remarkForm.remark })
      await loadJoinedClassrooms()
      message.success('备注已更新')
    }
  })
}

function editStudentRemark(member: ClassMemberVO) {
  remarkForm.classId = member.classId
  remarkForm.userId = member.userId
  remarkForm.remark = member.remark || ''
  Modal.confirm({
    title: '修改学生备注',
    content: () =>
      h(Input.TextArea, {
        value: remarkForm.remark,
        maxlength: 255,
        showCount: true,
        rows: 4,
        'onUpdate:value': (value: string) => {
          remarkForm.remark = value
        }
      }),
    okText: '保存',
    cancelText: '取消',
    async onOk() {
      await updateTeacherRemark({
        classId: remarkForm.classId,
        userId: remarkForm.userId,
        remark: remarkForm.remark
      })
      if (currentClassroom.value) {
        await loadStudents(currentClassroom.value)
      }
      message.success('备注已更新')
    }
  })
}

function confirmRemoveStudent(member: ClassMemberVO) {
  Modal.confirm({
    title: '移除学生',
    content: `确定将“${member.nickname || member.account || member.userId}”移出班级吗？`,
    okType: 'danger',
    okText: '移除',
    cancelText: '取消',
    async onOk() {
      await removeStudent({ classId: member.classId, userId: member.userId })
      if (currentClassroom.value) {
        await loadStudents(currentClassroom.value, 1)
        await loadCreatedClassrooms()
      }
      message.success('学生已移除')
    }
  })
}

async function toggleAssistant(member: ClassMemberVO) {
  try {
    if (member.memberRole === 2) {
      await cancelAssistant({ classId: member.classId, userId: member.userId })
      message.success('已取消助教')
    } else {
      await setAssistant({ classId: member.classId, userId: member.userId })
      message.success('已设置为助教')
    }
    if (currentClassroom.value) {
      await loadStudents(currentClassroom.value)
    }
  } catch (error) {
    message.error(error instanceof Error ? error.message : '操作失败')
  }
}

function formatDate(value?: string | null) {
  if (!value) return '长期有效'
  const parsed = dayjs(value)
  return parsed.isValid() ? parsed.format('YYYY-MM-DD HH:mm') : value
}

function roleText(role?: number | null) {
  if (role === 1) return '老师'
  if (role === 2) return '助教'
  return '学生'
}

function statusColor(status: number) {
  return status === 1 ? 'green' : 'red'
}

function statusText(status: number) {
  return status === 1 ? '正常' : '停用'
}

function classCover(record: ClassroomVO) {
  return record.coverUrl || `https://api.dicebear.com/9.x/shapes/svg?seed=${encodeURIComponent(record.code || record.name)}`
}
</script>

<template>
  <div class="classroom-page">
    <a-spin :spinning="loading">
      <section class="page-head">
        <div>
          <h1 class="page-title">我的班级</h1>
          <p class="page-subtitle">进入已有班级，或使用班级码加入新班级。</p>
        </div>
        <a-button v-if="isTeacher" type="primary" class="head-action" @click="openCreateModal">
          <template #icon>
            <PlusOutlined />
          </template>
          创建班级
        </a-button>
      </section>

      <section class="join-panel">
        <label for="classroom-code" class="join-title">
          <SearchOutlined aria-hidden="true" />
          <span>通过班级码加入</span>
        </label>
        <div class="join-controls">
          <a-input
            id="classroom-code"
            v-model:value="joinForm.code"
            class="join-input"
            placeholder="输入班级码"
            allow-clear
            @pressEnter="handleSearchClassroom"
          />
          <a-button :loading="joinLoading" @click="handleSearchClassroom">查询班级</a-button>
        </div>
        <div v-if="searchedClassroom" class="search-result">
          <img :src="classCover(searchedClassroom)" alt="" />
          <div class="search-result-main">
            <strong>{{ searchedClassroom.name }}</strong>
            <span>{{ searchedClassroom.teacherName || '暂无老师信息' }}</span>
          </div>
          <a-tag :color="statusColor(searchedClassroom.status)">
            {{ statusText(searchedClassroom.status) }}
          </a-tag>
          <a-button type="primary" :loading="joinLoading" @click="openJoinPasswordModal">加入</a-button>
        </div>
      </section>

      <a-tabs v-model:activeKey="activeTab" class="classroom-tabs">
        <a-tab-pane v-if="isTeacher" key="created" tab="我创建的班级">
          <a-table
            :columns="createdColumns"
            :scroll="{ x: 1000 }"
            :data-source="createdClassrooms"
            :loading="createdLoading"
            :pagination="{ current: createdPage.current, total: createdPage.total, pageSize: PAGE_SIZE }"
            row-key="id"
            @change="handleCreatedTableChange"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'classroom'">
                <RouterLink class="class-info class-link" :to="'/classroom/' + record.id">
                  <img :src="classCover(record)" alt="" />
                  <div>
                    <strong>{{ record.name }}</strong>
                    <span>{{ record.description || '暂无简介' }}</span>
                  </div>
                </RouterLink>
              </template>
              <template v-else-if="column.key === 'studentCount'">
                {{ record.studentCount || 0 }} / {{ record.maxStudentCount || '不限' }}
              </template>
              <template v-else-if="column.key === 'status'">
                <a-tag :color="statusColor(record.status)">{{ statusText(record.status) }}</a-tag>
              </template>
              <template v-else-if="column.key === 'join'">
                <span>{{ record.joinEnabled === 1 ? '允许加入' : '关闭加入' }}</span>
                <div class="muted">加入密码：{{ record.joinPassword || '-' }}</div>
                <div class="muted">{{ formatDate(record.joinExpireTime) }}</div>
              </template>
              <template v-else-if="column.key === 'action'">
                <a-space wrap>
                  <a-button size="small" @click="enterClassroom(record)">
                    <template #icon><EyeOutlined /></template>
                    详情
                  </a-button>
                  <a-button size="small" @click="openEditModal(record)">
                    <template #icon><EditOutlined /></template>
                    编辑
                  </a-button>
                  <a-button size="small" @click="loadStudents(record, 1)">
                    <template #icon><TeamOutlined /></template>
                    学生
                  </a-button>
                  <a-button size="small" @click="confirmStatusChange(record)">
                    {{ record.status === 1 ? '停用' : '启用' }}
                  </a-button>
                  <a-button size="small" danger @click="confirmDelete(record)">
                    <template #icon><DeleteOutlined /></template>
                  </a-button>
                </a-space>
              </template>
            </template>
          </a-table>
        </a-tab-pane>

        <a-tab-pane key="joined" :tab="isTeacher ? '我加入的班级' : '我的班级'">
          <a-table
            :columns="joinedColumns"
            :scroll="{ x: 760 }"
            :data-source="joinedClassrooms"
            :loading="joinedLoading"
            :pagination="{ current: joinedPage.current, total: joinedPage.total, pageSize: PAGE_SIZE }"
            row-key="id"
            @change="handleJoinedTableChange"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'classroom'">
                <RouterLink class="class-info class-link" :to="'/classroom/' + record.id">
                  <img :src="classCover(record)" alt="" />
                  <div>
                    <strong>{{ record.name }}</strong>
                    <span>{{ record.code }}</span>
                  </div>
                </RouterLink>
              </template>
              <template v-else-if="column.key === 'teacher'">
                {{ record.teacherName || '-' }}
              </template>
              <template v-else-if="column.key === 'memberRole'">
                <a-tag color="blue">{{ roleText(record.memberRole) }}</a-tag>
              </template>
              <template v-else-if="column.key === 'remark'">
                <span>{{ record.remark || '暂无备注' }}</span>
              </template>
              <template v-else-if="column.key === 'action'">
                <a-space wrap>
                  <a-button size="small" @click="enterClassroom(record)">
                    <template #icon><EyeOutlined /></template>
                    详情
                  </a-button>
                  <a-button size="small" @click="editMyRemark(record)">备注</a-button>
                  <a-button
                    v-if="String(record.teacherId) !== String(userStore.loginUser?.id)"
                    size="small"
                    danger
                    @click="confirmExit(record)"
                  >
                    退出
                  </a-button>
                </a-space>
              </template>
            </template>
          </a-table>
        </a-tab-pane>
      </a-tabs>
    </a-spin>

    <a-modal
      v-model:open="createModalOpen"
      title="创建班级"
      ok-text="创建"
      cancel-text="取消"
      :confirm-loading="submitLoading"
      @ok="handleCreateClassroom"
    >
      <a-form layout="vertical">
        <a-form-item label="班级名称" required>
          <a-input v-model:value="classroomForm.name" :maxlength="100" show-count />
        </a-form-item>
        <a-form-item label="班级简介">
          <a-textarea v-model:value="classroomForm.description" :maxlength="500" show-count />
        </a-form-item>
        <a-form-item label="封面图 URL">
          <a-input v-model:value="classroomForm.coverUrl" />
        </a-form-item>
        <div class="form-grid">
          <a-form-item label="人数上限">
            <a-input-number v-model:value="classroomForm.maxStudentCount" :min="1" class="full-input" />
          </a-form-item>
          <a-form-item label="允许加入">
            <a-switch v-model:checked="classroomForm.joinEnabled" />
          </a-form-item>
        </div>
        <a-form-item label="加入密码" required>
          <a-input
            v-model:value="classroomForm.joinPassword"
            :maxlength="6"
            show-count
            placeholder="请输入 6 位数字或字母"
          />
        </a-form-item>
        <a-form-item label="加入截止时间">
          <a-date-picker
            v-model:value="classroomForm.joinExpireTime"
            show-time
            value-format="YYYY-MM-DDTHH:mm:ss"
            format="YYYY-MM-DD HH:mm:ss"
            class="full-input"
            placeholder="不设置则长期有效"
          />
        </a-form-item>
      </a-form>
    </a-modal>

    <a-modal
      v-model:open="editModalOpen"
      title="编辑班级"
      ok-text="保存"
      cancel-text="取消"
      :confirm-loading="submitLoading"
      @ok="handleUpdateClassroom"
    >
      <a-form layout="vertical">
        <a-form-item label="班级名称" required>
          <a-input v-model:value="classroomForm.name" :maxlength="100" show-count />
        </a-form-item>
        <a-form-item label="班级简介">
          <a-textarea v-model:value="classroomForm.description" :maxlength="500" show-count />
        </a-form-item>
        <a-form-item label="封面图 URL">
          <a-input v-model:value="classroomForm.coverUrl" />
        </a-form-item>
        <div class="form-grid">
          <a-form-item label="人数上限">
            <a-input-number v-model:value="classroomForm.maxStudentCount" :min="1" class="full-input" />
          </a-form-item>
          <a-form-item label="允许加入">
            <a-switch v-model:checked="classroomForm.joinEnabled" />
          </a-form-item>
        </div>
        <a-form-item label="当前加入密码">
          <a-input
            v-model:value="classroomForm.joinPassword"
            :maxlength="6"
            show-count
            placeholder="请输入 6 位数字或字母"
          />
        </a-form-item>
        <a-form-item label="加入截止时间">
          <a-date-picker
            v-model:value="classroomForm.joinExpireTime"
            show-time
            value-format="YYYY-MM-DDTHH:mm:ss"
            format="YYYY-MM-DD HH:mm:ss"
            class="full-input"
            placeholder="不设置则长期有效"
          />
        </a-form-item>
      </a-form>
    </a-modal>

    <a-modal
      v-model:open="studentsModalOpen"
      :title="currentClassroom ? `${currentClassroom.name} · 学生列表` : '学生列表'"
      width="960px"
      :footer="null"
    >
      <a-table
        :columns="studentColumns"
        :scroll="{ x: 760 }"
        :data-source="students"
        :loading="studentLoading"
        :pagination="{ current: studentPage.current, total: studentPage.total, pageSize: 8 }"
        row-key="id"
        @change="handleStudentTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'student'">
            <div class="student-info">
              <a-avatar :src="record.avatar || undefined">{{ (record.nickname || record.account || '学').slice(0, 1) }}</a-avatar>
              <div>
                <strong>{{ record.nickname || record.account || record.userId }}</strong>
                <span>{{ record.account || '-' }}</span>
              </div>
            </div>
          </template>
          <template v-else-if="column.key === 'memberRole'">
            <a-tag :color="record.memberRole === 2 ? 'purple' : 'blue'">{{ roleText(record.memberRole) }}</a-tag>
          </template>
          <template v-else-if="column.key === 'remark'">
            {{ record.remark || '暂无备注' }}
          </template>
          <template v-else-if="column.key === 'joinTime'">
            {{ formatDate(record.joinTime) }}
          </template>
          <template v-else-if="column.key === 'action'">
            <a-space wrap>
              <a-button size="small" @click="editStudentRemark(record)">
                <template #icon><EditOutlined /></template>
                备注
              </a-button>
              <a-button size="small" @click="toggleAssistant(record)">
                <template #icon><UserSwitchOutlined /></template>
                {{ record.memberRole === 2 ? '取消助教' : '设为助教' }}
              </a-button>
              <a-button size="small" danger @click="confirmRemoveStudent(record)">
                <template #icon><UserDeleteOutlined /></template>
                移除
              </a-button>
            </a-space>
          </template>
        </template>
      </a-table>
    </a-modal>

    <a-drawer
      v-model:open="detailDrawerOpen"
      title="班级详情"
      width="420"
    >
      <a-spin :spinning="detailLoading">
        <div v-if="currentClassroom" class="detail-panel">
          <img :src="classCover(currentClassroom)" alt="" class="detail-cover" />
          <h2>{{ currentClassroom.name }}</h2>
          <p>{{ currentClassroom.description || '暂无简介' }}</p>
          <a-descriptions :column="1" size="small" bordered>
            <a-descriptions-item label="班级码">{{ currentClassroom.code }}</a-descriptions-item>
            <a-descriptions-item label="老师">{{ currentClassroom.teacherName || '-' }}</a-descriptions-item>
            <a-descriptions-item label="学生数">
              {{ currentClassroom.studentCount || 0 }} / {{ currentClassroom.maxStudentCount || '不限' }}
            </a-descriptions-item>
            <a-descriptions-item label="加入状态">
              {{ currentClassroom.joinEnabled === 1 ? '允许加入' : '关闭加入' }}
            </a-descriptions-item>
            <a-descriptions-item label="截止时间">
              {{ formatDate(currentClassroom.joinExpireTime) }}
            </a-descriptions-item>
            <a-descriptions-item label="班级状态">
              <a-tag :color="statusColor(currentClassroom.status)">{{ statusText(currentClassroom.status) }}</a-tag>
            </a-descriptions-item>
            <a-descriptions-item v-if="currentClassroom.memberRole !== null" label="我的身份">
              {{ roleText(currentClassroom.memberRole) }}
            </a-descriptions-item>
            <a-descriptions-item label="创建时间">
              {{ formatDate(currentClassroom.createTime) }}
            </a-descriptions-item>
          </a-descriptions>
        </div>
      </a-spin>
    </a-drawer>
  </div>
</template>

<style scoped>
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 24px;
}

.head-action {
  min-width: 116px;
  height: 40px;
}

.join-panel {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  align-items: center;
  gap: 16px;
  padding: 20px;
  margin-bottom: 20px;
  background: var(--color-bg-white);
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-lg);
}

.join-title {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-weight: 600;
  color: var(--color-text-primary);
}

.join-controls {
  display: grid;
  grid-template-columns: minmax(180px, 1fr) auto;
  gap: 8px;
  align-items: center;
}

.join-input {
  min-width: 0;
}

.search-result {
  grid-column: 2;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  padding-top: 4px;
}

.search-result-main {
  flex: 1;
}

.search-result img,
.class-info img {
  width: 40px;
  height: 40px;
  border-radius: var(--radius-md);
  object-fit: cover;
  background: var(--color-bg-gray);
}

.search-result div,
.class-info div,
.student-info div {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.search-result span,
.class-info span,
.student-info span,
.muted {
  color: var(--color-text-secondary);
  font-size: 12px;
}

.classroom-tabs {
  min-width: 0;
  padding: 20px;
  background: var(--color-bg-white);
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-lg);
}

.class-info,
.student-info {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.class-link {
  text-decoration: none;
}

.class-link:hover strong {
  color: var(--color-primary);
  text-decoration: underline;
}

.class-info strong,
.student-info strong {
  overflow: hidden;
  color: var(--color-text-primary);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
}

.full-input {
  width: 100%;
}

.detail-panel {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.detail-cover {
  width: 100%;
  aspect-ratio: 16 / 9;
  border-radius: var(--radius-lg);
  object-fit: cover;
  background: var(--color-bg-gray);
}

.detail-panel h2 {
  margin: 0;
  font-size: 22px;
  font-weight: 700;
}

.detail-panel p {
  margin: 0;
  color: var(--color-text-secondary);
}

@media (max-width: 900px) {
  .join-panel {
    grid-template-columns: 1fr;
  }

  .join-controls {
    grid-template-columns: 1fr;
  }

  .search-result {
    grid-column: 1;
  }
}

@media (max-width: 640px) {
  .page-head {
    flex-direction: column;
  }

  .head-action {
    width: 100%;
  }
  .join-panel,
  .classroom-tabs {
    padding: 12px;
  }

  .form-grid {
    grid-template-columns: 1fr;
  }
}
</style>
