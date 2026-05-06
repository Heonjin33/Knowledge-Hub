<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import dayjs, { Dayjs } from 'dayjs'
import { message, Modal } from 'ant-design-vue'
import {
  ArrowLeftOutlined,
  CalendarOutlined,
  CheckCircleOutlined,
  DeleteOutlined,
  DownloadOutlined,
  EditOutlined,
  EyeOutlined,
  FileOutlined,
  NotificationOutlined,
  PlusOutlined,
  PushpinFilled,
  TeamOutlined,
  UploadOutlined
} from '@ant-design/icons-vue'
import { useUserStore } from '@/stores'
import {
  createClassAnnouncement,
  deleteClassAnnouncement,
  deleteClassCalendarEvent,
  deleteClassSharedFile,
  getClassAnnouncementReadStatus,
  getClassAnnouncements,
  getClassCalendarEvents,
  getClassSharedFiles,
  getClassSpaceMembers,
  getClassroomDetail,
  markClassAnnouncementRead,
  saveClassCalendarEvent,
  updateClassAnnouncement,
  uploadClassSharedFile,
  withdrawClassAnnouncement
} from '@/api'
import type {
  AnnouncementReadStatusVO,
  CalendarEventSaveRequest,
  ClassAnnouncementVO,
  ClassCalendarEventVO,
  ClassMemberVO,
  ClassSharedFileVO,
  ClassroomVO
} from '@/types'

interface AnnouncementFormState {
  announcementId?: string
  title: string
  content: string
  pinned: boolean
  publishTime?: Dayjs
}

interface EventFormState {
  eventId?: string
  title: string
  content: string
  eventType: string
  startTime?: Dayjs
  endTime?: Dayjs
}

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const classId = computed(() => String(route.params.classId || ''))
const loading = ref(false)
const membersLoading = ref(false)
const filesLoading = ref(false)
const announcementsLoading = ref(false)
const eventsLoading = ref(false)
const submitLoading = ref(false)
const uploadLoading = ref(false)
const membersModalOpen = ref(false)
const announcementsMoreOpen = ref(false)
const calendarDetailOpen = ref(false)
const announcementModalOpen = ref(false)
const eventModalOpen = ref(false)
const readStatusOpen = ref(false)
const uploadDescription = ref('')
const memberVisibleCount = ref(24)
const announcementVisibleCount = ref(10)
const classroom = ref<ClassroomVO | null>(null)
const members = ref<ClassMemberVO[]>([])
const files = ref<ClassSharedFileVO[]>([])
const announcements = ref<ClassAnnouncementVO[]>([])
const events = ref<ClassCalendarEventVO[]>([])
const readStatus = ref<AnnouncementReadStatusVO | null>(null)

const announcementForm = reactive<AnnouncementFormState>({
  title: '',
  content: '',
  pinned: false,
  publishTime: undefined
})

const eventForm = reactive<EventFormState>({
  title: '',
  content: '',
  eventType: 'exam',
  startTime: undefined,
  endTime: undefined
})

const classAvatarUrl = computed(() => {
  const classroomValue = classroom.value
  return classroomValue?.coverUrl || `https://api.dicebear.com/9.x/shapes/svg?seed=${encodeURIComponent(classroomValue?.code || classroomValue?.name || 'class')}`
})
const visibleMembers = computed(() => members.value.slice(0, 12))
const modalMembers = computed(() => members.value.slice(0, memberVisibleCount.value))
const isTeacher = computed(() => userStore.isAdmin || classroom.value?.memberRole === 1 || String(classroom.value?.teacherId) === String(userStore.loginUser?.id))
const isAssistant = computed(() => classroom.value?.memberRole === 2)
const canPublishAnnouncement = computed(() => isTeacher.value || isAssistant.value)
const activeAnnouncements = computed(() => announcements.value.filter(item => item.status === 1))
const withdrawnAnnouncements = computed(() => announcements.value.filter(item => item.status === 0))
const previewAnnouncements = computed(() => {
  const pinned = activeAnnouncements.value.filter(item => item.pinned === 1).slice(0, 2)
  if (pinned.length >= 2) return pinned
  const normal = activeAnnouncements.value.filter(item => item.pinned !== 1)
  return [...pinned, ...normal].slice(0, 2)
})
const modalAnnouncements = computed(() => activeAnnouncements.value.slice(0, announcementVisibleCount.value))
const calendarPreviewDays = computed(() => {
  const firstEvent = events.value[0]
  return buildCalendarDays(firstEvent?.startTime ? dayjs(firstEvent.startTime) : dayjs(), 6)
})
const fullCalendarDays = computed(() => {
  if (!events.value.length) {
    return calendarPreviewDays.value
  }
  const starts = events.value.map(item => dayjs(item.startTime)).filter(item => item.isValid())
  const ends = events.value.map(item => dayjs(item.endTime || item.startTime)).filter(item => item.isValid())
  const minStart = starts.reduce((min, item) => (item.isBefore(min) ? item : min), starts[0])
  const maxEnd = ends.reduce((max, item) => (item.isAfter(max) ? item : max), ends[0])
  return buildCalendarDays(minStart, Math.max(maxEnd.diff(startOfWeek(minStart), 'day'), 6))
})
const calendarHours = computed(() => {
  const validHours = events.value
    .map(item => dayjs(item.startTime))
    .filter(item => item.isValid())
    .map(item => item.hour())
  const start = Math.min(8, ...validHours)
  const end = Math.max(20, ...validHours)
  return Array.from({ length: end - start + 1 }, (_, index) => start + index)
})

onMounted(async () => {
  await userStore.fetchLoginUser()
  await loadSpace()
})

async function loadSpace() {
  if (!classId.value) return
  loading.value = true
  try {
    const detailRes = await getClassroomDetail(classId.value)
    classroom.value = detailRes.data.data
    await Promise.all([
      loadMembers(),
      loadFiles(),
      loadAnnouncements(),
      loadEvents()
    ])
  } catch (error) {
    message.error(error instanceof Error ? error.message : '加载班级空间失败')
  } finally {
    loading.value = false
  }
}

async function loadMembers() {
  membersLoading.value = true
  try {
    const res = await getClassSpaceMembers(classId.value)
    members.value = res.data.data || []
  } finally {
    membersLoading.value = false
  }
}

async function loadFiles() {
  filesLoading.value = true
  try {
    const res = await getClassSharedFiles(classId.value)
    files.value = res.data.data || []
  } finally {
    filesLoading.value = false
  }
}

async function loadAnnouncements() {
  announcementsLoading.value = true
  try {
    const res = await getClassAnnouncements(classId.value)
    announcements.value = res.data.data || []
  } finally {
    announcementsLoading.value = false
  }
}

async function loadEvents() {
  eventsLoading.value = true
  try {
    const res = await getClassCalendarEvents(classId.value)
    events.value = res.data.data || []
  } finally {
    eventsLoading.value = false
  }
}

function resetAnnouncementForm() {
  announcementForm.announcementId = undefined
  announcementForm.title = ''
  announcementForm.content = ''
  announcementForm.pinned = false
  announcementForm.publishTime = undefined
}

function openAnnouncementModal(record?: ClassAnnouncementVO) {
  if (record) {
    announcementForm.announcementId = record.id
    announcementForm.title = record.title
    announcementForm.content = record.content
    announcementForm.pinned = record.pinned === 1
    announcementForm.publishTime = record.publishTime ? dayjs(record.publishTime) : undefined
  } else {
    resetAnnouncementForm()
  }
  announcementModalOpen.value = true
}

async function submitAnnouncement() {
  if (!announcementForm.title.trim() || !announcementForm.content.trim()) {
    message.warning('请填写公告标题和内容')
    return
  }
  submitLoading.value = true
  try {
    const payload = {
      title: announcementForm.title.trim(),
      content: announcementForm.content.trim(),
      pinned: announcementForm.pinned ? 1 : 0,
      publishTime: announcementForm.publishTime?.format('YYYY-MM-DDTHH:mm:ss') || null
    }
    if (announcementForm.announcementId) {
      await updateClassAnnouncement({ ...payload, announcementId: announcementForm.announcementId })
      message.success('公告已更新')
    } else {
      await createClassAnnouncement({ ...payload, classId: classId.value })
      message.success('公告已发布')
    }
    announcementModalOpen.value = false
    await loadAnnouncements()
  } catch (error) {
    message.error(error instanceof Error ? error.message : '公告保存失败')
  } finally {
    submitLoading.value = false
  }
}

async function markRead(record: ClassAnnouncementVO) {
  try {
    await markClassAnnouncementRead(record.id)
    await loadAnnouncements()
    message.success('已标记为已读')
  } catch (error) {
    message.error(error instanceof Error ? error.message : '标记已读失败')
  }
}

async function showReadStatus(record: ClassAnnouncementVO) {
  try {
    const res = await getClassAnnouncementReadStatus(record.id)
    readStatus.value = res.data.data
    readStatusOpen.value = true
  } catch (error) {
    message.error(error instanceof Error ? error.message : '加载阅读状态失败')
  }
}

function confirmWithdraw(record: ClassAnnouncementVO) {
  Modal.confirm({
    title: '撤回公告',
    content: `确定撤回“${record.title}”吗？`,
    okText: '撤回',
    cancelText: '取消',
    async onOk() {
      await withdrawClassAnnouncement(record.id)
      await loadAnnouncements()
      message.success('公告已撤回')
    }
  })
}

function confirmDeleteAnnouncement(record: ClassAnnouncementVO) {
  Modal.confirm({
    title: '删除公告',
    content: `确定删除“${record.title}”吗？`,
    okText: '删除',
    okType: 'danger',
    cancelText: '取消',
    async onOk() {
      await deleteClassAnnouncement(record.id)
      await loadAnnouncements()
      message.success('公告已删除')
    }
  })
}

async function handleUpload(option: { file: File; onSuccess?: (data: unknown) => void; onError?: (error: Error) => void }) {
  uploadLoading.value = true
  try {
    await uploadClassSharedFile(classId.value, option.file, uploadDescription.value)
    option.onSuccess?.({})
    uploadDescription.value = ''
    await loadFiles()
    message.success('文件已上传')
  } catch (error) {
    const uploadError = error instanceof Error ? error : new Error('文件上传失败')
    option.onError?.(uploadError)
    message.error(uploadError.message)
  } finally {
    uploadLoading.value = false
  }
}

function confirmDeleteFile(record: ClassSharedFileVO) {
  Modal.confirm({
    title: '删除共享文件',
    content: `确定删除“${record.originalName}”吗？`,
    okText: '删除',
    okType: 'danger',
    cancelText: '取消',
    async onOk() {
      await deleteClassSharedFile(record.id)
      await loadFiles()
      message.success('文件已删除')
    }
  })
}

function previewFile(record: ClassSharedFileVO) {
  if (!canPreviewFile(record)) {
    message.info('暂不支持预览，请下载')
    return
  }
  window.open(record.previewUrl || record.downloadUrl, '_blank', 'noopener')
}

function resetEventForm() {
  eventForm.eventId = undefined
  eventForm.title = ''
  eventForm.content = ''
  eventForm.eventType = 'exam'
  eventForm.startTime = undefined
  eventForm.endTime = undefined
}

function openEventModal(record?: ClassCalendarEventVO) {
  if (record) {
    eventForm.eventId = record.id
    eventForm.title = record.title
    eventForm.content = record.content || ''
    eventForm.eventType = record.eventType || 'other'
    eventForm.startTime = record.startTime ? dayjs(record.startTime) : undefined
    eventForm.endTime = record.endTime ? dayjs(record.endTime) : undefined
  } else {
    resetEventForm()
  }
  eventModalOpen.value = true
}

async function submitEvent() {
  if (!eventForm.title.trim() || !eventForm.startTime) {
    message.warning('请填写事件标题和开始时间')
    return
  }
  submitLoading.value = true
  try {
    const payload: CalendarEventSaveRequest = {
      eventId: eventForm.eventId,
      classId: classId.value,
      title: eventForm.title.trim(),
      content: eventForm.content.trim(),
      eventType: eventForm.eventType,
      startTime: eventForm.startTime.format('YYYY-MM-DDTHH:mm:ss'),
      endTime: eventForm.endTime?.format('YYYY-MM-DDTHH:mm:ss') || null
    }
    await saveClassCalendarEvent(payload)
    eventModalOpen.value = false
    await loadEvents()
    message.success(eventForm.eventId ? '日历事件已更新' : '日历事件已创建')
  } catch (error) {
    message.error(error instanceof Error ? error.message : '日历事件保存失败')
  } finally {
    submitLoading.value = false
  }
}

function confirmDeleteEvent(record: ClassCalendarEventVO) {
  Modal.confirm({
    title: '删除日历事件',
    content: `确定删除“${record.title}”吗？`,
    okText: '删除',
    okType: 'danger',
    cancelText: '取消',
    async onOk() {
      await deleteClassCalendarEvent(record.id)
      await loadEvents()
      message.success('日历事件已删除')
    }
  })
}

function formatDate(value?: string | null) {
  if (!value) return '-'
  const parsed = dayjs(value)
  return parsed.isValid() ? parsed.format('YYYY-MM-DD HH:mm') : value
}

function formatFileSize(size: number) {
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`
  return `${(size / 1024 / 1024).toFixed(1)} MB`
}

function roleText(role?: number | null) {
  if (role === 1) return '教师'
  if (role === 2) return '助教'
  return '学生'
}

function eventTypeText(type?: string) {
  const map: Record<string, string> = {
    exam: '考试',
    course: '课程',
    homework: '作业',
    other: '其他'
  }
  return map[type || 'other'] || '其他'
}

function eventTypeClass(type?: string) {
  const value = type || 'other'
  return ['exam', 'course', 'homework', 'other'].includes(value) ? value : 'other'
}

function displayMemberName(member: ClassMemberVO) {
  return member.remark || member.nickname || member.account || String(member.userId)
}

function userInitial(name?: string | null, fallback = '用') {
  return (name || fallback).slice(0, 1)
}

function startOfWeek(value: Dayjs) {
  return value.subtract((value.day() + 6) % 7, 'day').startOf('day')
}

function buildCalendarDays(base: Dayjs, dayOffset: number) {
  const start = startOfWeek(base)
  return Array.from({ length: dayOffset + 1 }, (_, index) => start.add(index, 'day'))
}

function eventsByDayAndHour(day: Dayjs, hour: number) {
  return events.value.filter(item => {
    const start = dayjs(item.startTime)
    return start.isValid() && start.isSame(day, 'day') && start.hour() === hour
  })
}

function canPreviewFile(record: ClassSharedFileVO) {
  const contentType = (record.contentType || '').toLowerCase()
  const extension = record.originalName.split('.').pop()?.toLowerCase()
  return contentType.startsWith('image/')
    || contentType === 'application/pdf'
    || ['pdf', 'png', 'jpg', 'jpeg', 'gif', 'bmp', 'webp', 'svg'].includes(extension || '')
}

function openAnnouncementsMore() {
  announcementVisibleCount.value = 10
  announcementsMoreOpen.value = true
}

function openMembersMore() {
  memberVisibleCount.value = 24
  membersModalOpen.value = true
}

function handleAnnouncementModalScroll(event: Event) {
  const target = event.currentTarget as HTMLElement
  if (target.scrollTop + target.clientHeight >= target.scrollHeight - 60) {
    announcementVisibleCount.value = Math.min(announcementVisibleCount.value + 10, activeAnnouncements.value.length)
  }
}

function handleMembersModalScroll(event: Event) {
  const target = event.currentTarget as HTMLElement
  if (target.scrollTop + target.clientHeight >= target.scrollHeight - 60) {
    memberVisibleCount.value = Math.min(memberVisibleCount.value + 24, members.value.length)
  }
}

function isSelfPublisher(record: ClassAnnouncementVO) {
  return String(record.publisherId) === String(userStore.loginUser?.id)
}
</script>

<template>
  <div class="class-space-page">
    <a-spin :spinning="loading">
      <section class="space-head">
        <a-button class="back-button" @click="router.push('/classroom')">
          <template #icon><ArrowLeftOutlined /></template>
        </a-button>
        <a-avatar class="class-avatar" :src="classAvatarUrl" :size="56">
          {{ userInitial(classroom?.name, '班') }}
        </a-avatar>
        <div class="head-copy">
          <h1>{{ classroom?.name || '班级空间' }}</h1>
          <p>{{ classroom?.description || '暂无班级简介' }}</p>
        </div>
        <div class="head-meta">
          <a-tag color="blue">{{ roleText(classroom?.memberRole) }}</a-tag>
          <span class="user-chip">
            <a-avatar :src="classroom?.teacherAvatar || undefined" :size="24">
              {{ userInitial(classroom?.teacherName, '师') }}
            </a-avatar>
            {{ classroom?.teacherName || '暂无教师信息' }}
          </span>
          <a-tag v-if="isTeacher && classroom?.joinPassword" color="green">
            加入密码：{{ classroom.joinPassword }}
          </a-tag>
        </div>
      </section>

      <a-row :gutter="[16, 16]">
        <a-col :xs="24" :xl="16">
          <section class="space-section">
            <div class="section-title">
              <NotificationOutlined />
              <h2>班级公告</h2>
              <a-button v-if="activeAnnouncements.length > 2" type="link" size="small" @click="openAnnouncementsMore">
                更多
              </a-button>
              <a-button v-if="canPublishAnnouncement" type="primary" size="small" @click="openAnnouncementModal()">
                <template #icon><PlusOutlined /></template>
                发布
              </a-button>
            </div>
            <a-spin :spinning="announcementsLoading">
              <a-empty v-if="!activeAnnouncements.length" description="暂无公告" />
              <div v-else class="announcement-list">
                <article v-for="item in previewAnnouncements" :key="item.id" class="announcement-item">
                  <div class="announcement-main">
                    <div class="announcement-title">
                      <PushpinFilled v-if="item.pinned === 1" />
                      <h3>{{ item.title }}</h3>
                      <a-tag v-if="!item.read" color="orange">未读</a-tag>
                    </div>
                    <p>{{ item.content }}</p>
                    <div class="announcement-meta">
                      <span class="user-chip">
                        <a-avatar :src="item.publisherAvatar || undefined" :size="22">
                          {{ userInitial(item.publisherName, '发') }}
                        </a-avatar>
                        {{ item.publisherName || '未知发布人' }}
                      </span>
                      <span>{{ formatDate(item.publishTime) }}</span>
                      <span>已读 {{ item.readCount }} / 未读 {{ item.unreadCount }}</span>
                    </div>
                  </div>
                  <a-space wrap>
                    <a-button v-if="!item.read" size="small" @click="markRead(item)">
                      <template #icon><CheckCircleOutlined /></template>
                      已读
                    </a-button>
                    <a-button v-if="isTeacher" size="small" @click="showReadStatus(item)">阅读状态</a-button>
                    <a-button v-if="isSelfPublisher(item)" size="small" @click="openAnnouncementModal(item)">
                      <template #icon><EditOutlined /></template>
                    </a-button>
                    <a-button v-if="isSelfPublisher(item)" size="small" @click="confirmWithdraw(item)">撤回</a-button>
                    <a-button v-if="isTeacher || isSelfPublisher(item)" size="small" danger @click="confirmDeleteAnnouncement(item)">
                      <template #icon><DeleteOutlined /></template>
                    </a-button>
                  </a-space>
                </article>
                <a-collapse v-if="withdrawnAnnouncements.length" ghost>
                  <a-collapse-panel key="withdrawn" header="已撤回公告">
                    <div v-for="item in withdrawnAnnouncements" :key="item.id" class="withdrawn-row">
                      <span>{{ item.title }}</span>
                      <span>{{ formatDate(item.updateTime) }}</span>
                    </div>
                  </a-collapse-panel>
                </a-collapse>
              </div>
            </a-spin>
          </section>

          <section class="space-section">
            <div class="section-title">
              <FileOutlined />
              <h2>班级共享文件</h2>
            </div>
            <div v-if="isTeacher" class="upload-line">
              <a-input v-model:value="uploadDescription" placeholder="文件说明（可选）" />
              <a-upload :custom-request="handleUpload" :show-upload-list="false">
                <a-button type="primary" :loading="uploadLoading">
                  <template #icon><UploadOutlined /></template>
                  上传文件
                </a-button>
              </a-upload>
            </div>
            <a-spin :spinning="filesLoading">
              <a-empty v-if="!files.length" description="暂无共享文件" />
              <a-list v-else :data-source="files" item-layout="horizontal">
                <template #renderItem="{ item }">
                  <a-list-item>
                    <template #actions>
                      <a-button type="link" @click="previewFile(item)">
                        <template #icon><EyeOutlined /></template>
                        预览
                      </a-button>
                      <a :href="item.downloadUrl">
                        <DownloadOutlined />
                        下载
                      </a>
                      <a-button v-if="isTeacher" type="link" danger @click="confirmDeleteFile(item)">删除</a-button>
                    </template>
                    <a-list-item-meta :title="item.originalName">
                      <template #description>
                        <span class="user-chip">
                          <a-avatar :src="item.uploaderAvatar || undefined" :size="22">
                            {{ userInitial(item.uploaderName, '传') }}
                          </a-avatar>
                          {{ item.uploaderName || '未知上传人' }}
                        </span>
                        · {{ formatFileSize(item.fileSize) }} · {{ formatDate(item.createTime) }}
                        <span v-if="item.description"> · {{ item.description }}</span>
                      </template>
                    </a-list-item-meta>
                  </a-list-item>
                </template>
              </a-list>
            </a-spin>
          </section>
        </a-col>

        <a-col :xs="24" :xl="8">
          <section class="space-section">
            <div class="section-title">
              <TeamOutlined />
              <h2>班级成员</h2>
              <a-tag>{{ members.length }} 人</a-tag>
            </div>
            <a-spin :spinning="membersLoading">
              <div class="member-grid">
                <div v-for="member in visibleMembers" :key="member.id" class="member-card" :title="displayMemberName(member)">
                  <a-avatar :src="member.avatar || undefined" :size="56">{{ userInitial(displayMemberName(member), '成') }}</a-avatar>
                  <span>{{ displayMemberName(member) }}</span>
                </div>
              </div>
              <a-button v-if="members.length > visibleMembers.length" type="link" @click="openMembersMore">
                查看更多
              </a-button>
            </a-spin>
          </section>

          <section class="space-section">
            <div class="section-title">
              <CalendarOutlined />
              <h2>班级日历</h2>
              <a-button v-if="events.length" type="link" size="small" @click="calendarDetailOpen = true">
                详情
              </a-button>
              <a-button v-if="isTeacher" type="primary" size="small" @click="openEventModal()">
                <template #icon><PlusOutlined /></template>
                添加
              </a-button>
            </div>
            <a-spin :spinning="eventsLoading">
              <a-empty v-if="!events.length" description="暂无日历事件" />
              <div v-else class="calendar-thumb">
                <div class="calendar-thumb-head">
                  <span v-for="day in calendarPreviewDays" :key="day.format('YYYY-MM-DD')">
                    {{ day.format('MM/DD') }}
                  </span>
                </div>
                <div class="calendar-thumb-body">
                  <div v-for="event in events.slice(0, 8)" :key="event.id" :class="['calendar-thumb-event', `event-${eventTypeClass(event.eventType)}`]">
                    <span>{{ dayjs(event.startTime).format('MM-DD HH:mm') }}</span>
                    <strong>{{ event.title }}</strong>
                  </div>
                </div>
              </div>
            </a-spin>
          </section>

          <section class="space-section">
            <div class="section-title">
              <h2>班级考试</h2>
            </div>
            <a-empty description="考试空间已预留，后续接入考试模块" />
          </section>
        </a-col>
      </a-row>
    </a-spin>

    <a-modal
      v-model:open="announcementModalOpen"
      :title="announcementForm.announcementId ? '编辑公告' : '发布公告'"
      ok-text="保存"
      cancel-text="取消"
      :confirm-loading="submitLoading"
      @ok="submitAnnouncement"
    >
      <a-form layout="vertical">
        <a-form-item label="标题" required>
          <a-input v-model:value="announcementForm.title" :maxlength="100" show-count />
        </a-form-item>
        <a-form-item label="内容" required>
          <a-textarea v-model:value="announcementForm.content" :rows="6" :maxlength="5000" show-count />
        </a-form-item>
        <a-form-item label="发布时间">
          <a-date-picker v-model:value="announcementForm.publishTime" show-time class="full-input" />
        </a-form-item>
        <a-checkbox v-model:checked="announcementForm.pinned">置顶公告</a-checkbox>
      </a-form>
    </a-modal>

    <a-modal v-model:open="readStatusOpen" title="公告阅读状态" :footer="null" width="720px">
      <div v-if="readStatus" class="read-status">
        <a-statistic title="已读人数" :value="readStatus.readCount" />
        <a-statistic title="未读人数" :value="readStatus.unreadCount" />
        <a-tabs>
          <a-tab-pane key="read" tab="已读">
            <a-list :data-source="readStatus.readMembers">
              <template #renderItem="{ item }">
                <a-list-item>
                  <span class="user-chip">
                    <a-avatar :src="item.avatar || undefined" :size="28">
                      {{ userInitial(displayMemberName(item), '成') }}
                    </a-avatar>
                    {{ displayMemberName(item) }}
                  </span>
                </a-list-item>
              </template>
            </a-list>
          </a-tab-pane>
          <a-tab-pane key="unread" tab="未读">
            <a-list :data-source="readStatus.unreadMembers">
              <template #renderItem="{ item }">
                <a-list-item>
                  <span class="user-chip">
                    <a-avatar :src="item.avatar || undefined" :size="28">
                      {{ userInitial(displayMemberName(item), '成') }}
                    </a-avatar>
                    {{ displayMemberName(item) }}
                  </span>
                </a-list-item>
              </template>
            </a-list>
          </a-tab-pane>
        </a-tabs>
      </div>
    </a-modal>

    <a-modal v-model:open="announcementsMoreOpen" title="全部公告" :footer="null" width="860px">
      <div class="modal-scroll-list" @scroll="handleAnnouncementModalScroll">
        <article v-for="item in modalAnnouncements" :key="item.id" class="announcement-item">
          <div class="announcement-main">
            <div class="announcement-title">
              <PushpinFilled v-if="item.pinned === 1" />
              <h3>{{ item.title }}</h3>
              <a-tag v-if="!item.read" color="orange">未读</a-tag>
            </div>
            <p>{{ item.content }}</p>
            <div class="announcement-meta">
              <span class="user-chip">
                <a-avatar :src="item.publisherAvatar || undefined" :size="22">
                  {{ userInitial(item.publisherName, '发') }}
                </a-avatar>
                {{ item.publisherName || '未知发布人' }}
              </span>
              <span>{{ formatDate(item.publishTime) }}</span>
              <span>已读 {{ item.readCount }} / 未读 {{ item.unreadCount }}</span>
            </div>
          </div>
          <a-space wrap>
            <a-button v-if="!item.read" size="small" @click="markRead(item)">
              <template #icon><CheckCircleOutlined /></template>
              已读
            </a-button>
            <a-button v-if="isTeacher" size="small" @click="showReadStatus(item)">阅读状态</a-button>
            <a-button v-if="isSelfPublisher(item)" size="small" @click="openAnnouncementModal(item)">
              <template #icon><EditOutlined /></template>
            </a-button>
            <a-button v-if="isSelfPublisher(item)" size="small" @click="confirmWithdraw(item)">撤回</a-button>
            <a-button v-if="isTeacher || isSelfPublisher(item)" size="small" danger @click="confirmDeleteAnnouncement(item)">
              <template #icon><DeleteOutlined /></template>
            </a-button>
          </a-space>
        </article>
        <div v-if="modalAnnouncements.length < activeAnnouncements.length" class="scroll-hint">继续向下滚动加载更多</div>
      </div>
    </a-modal>

    <a-modal v-model:open="membersModalOpen" title="全部班级成员" :footer="null" width="760px">
      <div class="modal-scroll-list" @scroll="handleMembersModalScroll">
        <div class="member-grid member-grid-modal">
          <div v-for="member in modalMembers" :key="member.id" class="member-card" :title="displayMemberName(member)">
            <a-avatar :src="member.avatar || undefined" :size="64">{{ userInitial(displayMemberName(member), '成') }}</a-avatar>
            <span>{{ displayMemberName(member) }}</span>
          </div>
        </div>
        <div v-if="modalMembers.length < members.length" class="scroll-hint">继续向下滚动加载更多</div>
      </div>
    </a-modal>

    <a-modal v-model:open="calendarDetailOpen" title="班级日历详情" :footer="null" width="94vw" wrap-class-name="calendar-modal">
      <div class="calendar-board">
        <div class="calendar-grid" :style="{ gridTemplateColumns: `72px repeat(${fullCalendarDays.length}, minmax(150px, 1fr))` }">
          <div class="calendar-corner"></div>
          <div v-for="day in fullCalendarDays" :key="day.format('YYYY-MM-DD')" class="calendar-day-head">
            <strong>{{ day.format('MM月DD日') }}</strong>
            <span>{{ ['周日', '周一', '周二', '周三', '周四', '周五', '周六'][day.day()] }}</span>
          </div>
          <template v-for="hour in calendarHours" :key="hour">
            <div class="calendar-hour">{{ `${hour}:00` }}</div>
            <div v-for="day in fullCalendarDays" :key="`${day.format('YYYY-MM-DD')}-${hour}`" class="calendar-cell">
              <div
                v-for="event in eventsByDayAndHour(day, hour)"
                :key="event.id"
                :class="['calendar-event-chip', `event-${eventTypeClass(event.eventType)}`]"
              >
                <span>{{ dayjs(event.startTime).format('HH:mm') }}</span>
                <strong>{{ event.title }}</strong>
                <small>{{ eventTypeText(event.eventType) }}</small>
                <span class="user-chip calendar-creator">
                  <a-avatar :src="event.creatorAvatar || undefined" :size="18">
                    {{ userInitial(event.creatorName, '创') }}
                  </a-avatar>
                  {{ event.creatorName || '未知创建人' }}
                </span>
                <a-space v-if="isTeacher" class="calendar-actions">
                  <a-button size="small" @click="openEventModal(event)">
                    <template #icon><EditOutlined /></template>
                  </a-button>
                  <a-button size="small" danger @click="confirmDeleteEvent(event)">
                    <template #icon><DeleteOutlined /></template>
                  </a-button>
                </a-space>
              </div>
            </div>
          </template>
        </div>
      </div>
    </a-modal>

    <a-modal
      v-model:open="eventModalOpen"
      :title="eventForm.eventId ? '编辑日历事件' : '添加日历事件'"
      ok-text="保存"
      cancel-text="取消"
      :confirm-loading="submitLoading"
      @ok="submitEvent"
    >
      <a-form layout="vertical">
        <a-form-item label="标题" required>
          <a-input v-model:value="eventForm.title" :maxlength="100" show-count />
        </a-form-item>
        <a-form-item label="类型">
          <a-select v-model:value="eventForm.eventType">
            <a-select-option value="exam">考试</a-select-option>
            <a-select-option value="course">课程</a-select-option>
            <a-select-option value="homework">作业</a-select-option>
            <a-select-option value="other">其他</a-select-option>
          </a-select>
        </a-form-item>
        <a-form-item label="开始时间" required>
          <a-date-picker v-model:value="eventForm.startTime" show-time class="full-input" />
        </a-form-item>
        <a-form-item label="结束时间">
          <a-date-picker v-model:value="eventForm.endTime" show-time class="full-input" />
        </a-form-item>
        <a-form-item label="说明">
          <a-textarea v-model:value="eventForm.content" :rows="4" :maxlength="1000" show-count />
        </a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>

<style scoped>
.class-space-page {
  padding: 8px;
}

.space-head {
  display: grid;
  grid-template-columns: auto auto minmax(0, 1fr) auto;
  gap: 16px;
  align-items: center;
  padding: 20px;
  margin-bottom: 16px;
  background: var(--color-bg-white);
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-lg);
}

.back-button {
  width: 40px;
  height: 40px;
}

.class-avatar {
  flex: 0 0 auto;
  border: 1px solid var(--color-border-light);
}

.head-copy h1 {
  margin: 0;
  font-size: 24px;
  font-weight: 700;
  color: var(--color-text-primary);
}

.head-copy p {
  margin: 6px 0 0;
  color: var(--color-text-secondary);
}

.head-meta {
  display: flex;
  gap: 8px;
  align-items: center;
  color: var(--color-text-secondary);
}

.space-section {
  padding: 18px;
  background: var(--color-bg-white);
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-lg);
}

.space-section + .space-section {
  margin-top: 16px;
}

.section-title {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-bottom: 14px;
}

.section-title h2 {
  flex: 1;
  margin: 0;
  font-size: 17px;
  font-weight: 700;
  color: var(--color-text-primary);
}

.announcement-list,
.event-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.announcement-item {
  display: flex;
  gap: 16px;
  justify-content: space-between;
  padding: 14px;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-md);
}

.announcement-main {
  flex: 1;
  min-width: 0;
}

.announcement-title {
  display: flex;
  gap: 8px;
  align-items: center;
}

.announcement-title h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
}

.announcement-main p {
  margin: 8px 0;
  color: var(--color-text-primary);
  white-space: pre-wrap;
}

.announcement-meta,
.withdrawn-row {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  color: var(--color-text-secondary);
  font-size: 12px;
}

.user-chip {
  display: inline-flex;
  gap: 6px;
  align-items: center;
  min-width: 0;
  vertical-align: middle;
}

.upload-line {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 10px;
  margin-bottom: 12px;
}

.event-item {
  display: flex;
  gap: 12px;
  align-items: center;
  padding: 10px;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-md);
}

.event-main {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}

.event-main span,
.event-main p {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: 12px;
}

.member-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px 12px;
}

.member-grid-modal {
  grid-template-columns: repeat(auto-fill, minmax(86px, 1fr));
}

.member-card {
  display: flex;
  min-width: 0;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  color: var(--color-text-secondary);
  text-align: center;
}

.member-card span {
  width: 100%;
  overflow: hidden;
  font-size: 13px;
  line-height: 1.2;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.date-badge {
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 54px;
  padding: 6px;
  color: #0f766e;
  background: #ecfdf5;
  border-radius: var(--radius-md);
}

.date-badge span {
  font-weight: 700;
}

.date-badge small {
  font-size: 11px;
}

.modal-scroll-list {
  display: flex;
  max-height: 68vh;
  flex-direction: column;
  gap: 12px;
  overflow-y: auto;
  padding-right: 6px;
}

.scroll-hint {
  padding: 8px 0;
  color: var(--color-text-secondary);
  font-size: 12px;
  text-align: center;
}

.calendar-thumb {
  overflow: hidden;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-md);
}

.calendar-thumb-head {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  border-bottom: 1px solid var(--color-border-light);
  background: #f8fafc;
}

.calendar-thumb-head span {
  padding: 8px 4px;
  color: var(--color-text-secondary);
  font-size: 11px;
  text-align: center;
}

.calendar-thumb-body {
  display: grid;
  min-height: 220px;
  padding: 10px;
  gap: 8px;
  background-image: linear-gradient(#eef2f7 1px, transparent 1px);
  background-size: 100% 42px;
}

.calendar-thumb-event,
.calendar-event-chip {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 2px;
  padding: 8px;
  overflow: hidden;
  border-left: 4px solid currentColor;
  border-radius: var(--radius-md);
}

.calendar-thumb-event span,
.calendar-event-chip span,
.calendar-event-chip small {
  font-size: 11px;
  line-height: 1.2;
}

.calendar-thumb-event strong,
.calendar-event-chip strong {
  overflow: hidden;
  font-size: 13px;
  line-height: 1.25;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.event-exam {
  color: #b91c1c;
  background: #fee2e2;
}

.event-course {
  color: #0369a1;
  background: #e0f2fe;
}

.event-homework {
  color: #92400e;
  background: #fef3c7;
}

.event-other {
  color: #047857;
  background: #d1fae5;
}

.calendar-board {
  max-height: 72vh;
  overflow: auto;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-md);
}

.calendar-grid {
  display: grid;
  min-width: 960px;
}

.calendar-corner,
.calendar-day-head,
.calendar-hour,
.calendar-cell {
  border-right: 1px solid var(--color-border-light);
  border-bottom: 1px solid var(--color-border-light);
}

.calendar-corner,
.calendar-day-head {
  position: sticky;
  top: 0;
  z-index: 2;
  background: #fff;
}

.calendar-corner {
  left: 0;
  z-index: 3;
}

.calendar-day-head {
  display: flex;
  min-height: 56px;
  flex-direction: column;
  justify-content: center;
  padding: 8px;
}

.calendar-day-head span {
  color: var(--color-text-secondary);
  font-size: 12px;
}

.calendar-hour {
  position: sticky;
  left: 0;
  z-index: 1;
  min-height: 88px;
  padding: 8px;
  color: var(--color-text-secondary);
  background: #fff;
  font-size: 12px;
}

.calendar-cell {
  min-height: 88px;
  padding: 6px;
  background: #fff;
}

.calendar-event-chip {
  margin-bottom: 6px;
}

.calendar-creator {
  color: inherit;
  opacity: 0.85;
}

.calendar-actions {
  margin-top: 4px;
}

.read-status {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
}

.read-status :deep(.ant-tabs) {
  grid-column: 1 / -1;
}

.full-input {
  width: 100%;
}

@media (max-width: 720px) {
  .space-head {
    grid-template-columns: auto auto minmax(0, 1fr);
  }

  .head-meta {
    grid-column: 1 / -1;
  }

  .member-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .announcement-item,
  .upload-line {
    grid-template-columns: 1fr;
  }

  .announcement-item {
    flex-direction: column;
  }
}
</style>
