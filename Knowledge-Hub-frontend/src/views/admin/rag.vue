<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import dayjs from 'dayjs'
import { message } from 'ant-design-vue'
import {
  CloudUploadOutlined,
  DatabaseOutlined,
  FileTextOutlined,
  ReloadOutlined,
  SearchOutlined,
  UploadOutlined
} from '@ant-design/icons-vue'
import { ingestRagDocument, listRagDocuments, searchRagTest, uploadRagDocument } from '@/api'
import type { RagDocument, RagSearchMatch } from '@/types'

const documents = ref<RagDocument[]>([])
const matches = ref<RagSearchMatch[]>([])
const fileInput = ref<HTMLInputElement | null>(null)
const selectedFile = ref<File | null>(null)
const loading = ref(false)
const uploading = ref(false)
const searching = ref(false)
const ingestingId = ref<string | null>(null)

const searchForm = reactive({
  query: '',
  maxResults: 5,
  minScore: 0.65
})

const documentColumns = [
  { title: '文档', key: 'document' },
  { title: '大小', key: 'fileSize', width: 110 },
  { title: '状态', key: 'status', width: 110 },
  { title: '切片 / 向量', key: 'segments', width: 140 },
  { title: '更新时间', key: 'updateTime', width: 170 },
  { title: '操作', key: 'action', width: 140 }
]

onMounted(() => {
  void loadDocuments()
})

async function loadDocuments() {
  loading.value = true
  try {
    const res = await listRagDocuments()
    documents.value = res.data.data || []
  } catch (error) {
    message.error(error instanceof Error ? error.message : '加载知识文档失败')
  } finally {
    loading.value = false
  }
}

function openFilePicker() {
  fileInput.value?.click()
}

function handleFileChange(event: Event) {
  const input = event.target as HTMLInputElement
  selectedFile.value = input.files?.[0] || null
}

async function handleUpload() {
  if (!selectedFile.value) {
    message.warning('请先选择 docx 文档')
    return
  }

  uploading.value = true
  try {
    await uploadRagDocument(selectedFile.value)
    selectedFile.value = null
    if (fileInput.value) {
      fileInput.value.value = ''
    }
    await loadDocuments()
    message.success('知识文档已上传')
  } catch (error) {
    message.error(error instanceof Error ? error.message : '上传知识文档失败')
  } finally {
    uploading.value = false
  }
}

async function handleIngest(record: RagDocument) {
  if (record.status === 1 || record.status === 3) {
    return
  }

  ingestingId.value = String(record.id)
  try {
    await ingestRagDocument(String(record.id))
    await loadDocuments()
    message.success('知识文档已入库')
  } catch (error) {
    await loadDocuments()
    message.error(error instanceof Error ? error.message : '知识文档入库失败')
  } finally {
    ingestingId.value = null
  }
}

async function handleSearch() {
  const query = searchForm.query.trim()
  if (!query) {
    message.warning('请输入测试问题')
    return
  }

  searching.value = true
  try {
    const res = await searchRagTest({
      query,
      maxResults: searchForm.maxResults,
      minScore: searchForm.minScore
    })
    matches.value = res.data.data || []
    if (matches.value.length === 0) {
      message.info('没有召回到符合阈值的知识片段')
    }
  } catch (error) {
    message.error(error instanceof Error ? error.message : '召回测试失败')
  } finally {
    searching.value = false
  }
}

function statusColor(status: number) {
  if (status === 1) return 'green'
  if (status === 2) return 'red'
  if (status === 3) return 'blue'
  return 'default'
}

function statusText(status: number) {
  if (status === 1) return '已入库'
  if (status === 2) return '失败'
  if (status === 3) return '入库中'
  return '已上传'
}

function formatSize(size: number) {
  if (!size) return '-'
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`
  return `${(size / 1024 / 1024).toFixed(2)} MB`
}

function formatDate(value?: string | null) {
  if (!value) return '-'
  const parsed = dayjs(value)
  return parsed.isValid() ? parsed.format('YYYY-MM-DD HH:mm') : value
}

function formatScore(score: number) {
  return Number(score || 0).toFixed(3)
}
</script>

<template>
  <div class="rag-admin-page">
    <section class="page-head">
      <div>
        <h1 class="page-title">RAG 知识库</h1>
        <p class="page-subtitle">上传文档、管理入库状态，并检查问题能召回哪些片段。</p>
      </div>
      <a-button :loading="loading" @click="loadDocuments">
        <template #icon>
          <ReloadOutlined />
        </template>
        刷新
      </a-button>
    </section>

    <section class="upload-panel">
      <h2 class="panel-title"><CloudUploadOutlined aria-hidden="true" />上传知识文档</h2>
      <div class="upload-controls">
        <input
          ref="fileInput"
          class="file-input"
          type="file"
          accept=".docx"
          @change="handleFileChange"
        />
        <a-button @click="openFilePicker">
          <template #icon>
            <UploadOutlined />
          </template>
          选择 DOCX
        </a-button>
        <div class="selected-file">
          {{ selectedFile?.name || '暂未选择文档' }}
        </div>
        <a-button type="primary" :loading="uploading" @click="handleUpload">
          上传
        </a-button>
      </div>
    </section>

    <section class="document-panel">
      <h2 class="panel-title">知识文档</h2>
      <a-table
        :columns="documentColumns"
        :scroll="{ x: 920 }"
        :data-source="documents"
        :loading="loading"
        :pagination="{ pageSize: 8 }"
        row-key="id"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'document'">
            <div class="document-info">
              <div class="document-icon">
                <FileTextOutlined />
              </div>
              <div>
                <strong>{{ record.originalName }}</strong>
                <span>{{ record.fileName }}</span>
                <small v-if="record.errorMessage">{{ record.errorMessage }}</small>
              </div>
            </div>
          </template>
          <template v-else-if="column.key === 'fileSize'">
            {{ formatSize(record.fileSize) }}
          </template>
          <template v-else-if="column.key === 'status'">
            <a-tag :color="statusColor(record.status)">
              {{ statusText(record.status) }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'segments'">
            {{ record.segmentCount || 0 }} / {{ record.vectorCount || 0 }}
          </template>
          <template v-else-if="column.key === 'updateTime'">
            {{ formatDate(record.updateTime) }}
          </template>
          <template v-else-if="column.key === 'action'">
            <a-button
              size="small"
              type="primary"
              :disabled="record.status === 1 || record.status === 3"
              :loading="ingestingId === String(record.id)"
              @click="handleIngest(record)"
            >
              入库
            </a-button>
          </template>
        </template>
      </a-table>
    </section>

    <section class="search-panel">
      <h2 class="panel-title"><SearchOutlined aria-hidden="true" />召回测试</h2>
      <div class="search-controls">
        <a-textarea
          v-model:value="searchForm.query"
          :rows="3"
          aria-label="测试问题"
          placeholder="输入要测试的问题"
        />
        <div class="search-options">
          <a-input-number
            v-model:value="searchForm.maxResults"
            :min="1"
            :max="20"
            addon-before="最多召回"
          />
          <a-input-number
            v-model:value="searchForm.minScore"
            :min="0"
            :max="1"
            :step="0.05"
            addon-before="最低分"
          />
          <a-button type="primary" :loading="searching" @click="handleSearch">
            <template #icon>
              <DatabaseOutlined />
            </template>
            测试召回
          </a-button>
        </div>
      </div>
      <div class="matches">
        <div v-for="match in matches" :key="match.embeddingId" class="match-item">
          <div class="match-meta">
            <strong>相关度 {{ formatScore(match.score) }}</strong>
            <span>{{ match.fileName || '未知文档' }}</span>
            <span>片段 {{ match.chunkIndex ?? '—' }}</span>
          </div>
          <p>{{ match.text }}</p>
        </div>
        <a-empty v-if="!searching && matches.length === 0" description="暂无召回结果" />
      </div>
    </section>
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

.upload-panel,
.document-panel,
.search-panel {
  padding: 20px;
  margin-bottom: 20px;
  background: var(--color-bg-white);
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-lg);
}

.panel-title {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 16px;
  font-size: 16px;
  font-weight: 700;
  color: var(--color-text-primary);
}

.upload-controls {
  display: grid;
  grid-template-columns: auto minmax(180px, 1fr) auto;
  gap: 12px;
  align-items: center;
}

.file-input {
  display: none;
}

.selected-file {
  min-width: 0;
  color: var(--color-text-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.document-info {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.document-icon {
  width: 36px;
  height: 36px;
  display: grid;
  place-items: center;
  color: var(--color-primary);
  background: var(--color-accent-soft);
  border-radius: var(--radius-md);
}

.document-info div:last-child {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.document-info strong {
  color: var(--color-text-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.document-info span,
.document-info small {
  color: var(--color-text-secondary);
  font-size: 12px;
}

.document-info small {
  color: var(--color-error);
}

.search-controls {
  display: grid;
  gap: 12px;
}

.search-options {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.matches {
  display: grid;
  gap: 12px;
  margin-top: 16px;
}

.match-item {
  padding: 16px;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-md);
  background: var(--color-bg-gray);
}

.match-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 12px;
  margin-bottom: 8px;
  color: var(--color-text-secondary);
  font-size: 12px;
}

.match-item p {
  margin: 0;
  color: var(--color-text-primary);
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

@media (max-width: 720px) {
  .page-head {
    flex-direction: column;
  }

  .upload-controls {
    grid-template-columns: minmax(0, 1fr);
  }

  .upload-panel,
  .document-panel,
  .search-panel {
    padding: 12px;
  }
}
</style>
