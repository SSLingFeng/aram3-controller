<template>
  <div class="page">
    <div class="page-header">
      <h2>{{ $t('instanceMods.title') }}</h2>
      <div class="header-actions">
        <el-upload
          v-if="canManageMod"
          ref="presetUpload"
          :show-file-list="false"
          :http-request="importPreset"
          accept=".html,.htm"
        >
          <el-button :loading="importingPreset">{{ $t('instanceMods.importPreset') }}</el-button>
        </el-upload>
        <el-button type="primary" :loading="saving" :disabled="!instanceId || !canManageMod" @click="save">{{ $t('instanceMods.saveInstanceConfig') }}</el-button>
      </div>
    </div>

    <el-form inline>
      <el-form-item :label="$t('instanceMods.instance')">
        <el-select v-model="instanceId" :placeholder="$t('instanceMods.selectInstance')" style="width:220px" @change="loadSelection">
          <el-option v-for="i in instances" :key="i.id" :label="`${i.name} (${i.code})`" :value="i.id" />
        </el-select>
      </el-form-item>
      <el-form-item :label="$t('common.search')">
        <el-input v-model="keyword" :placeholder="$t('instanceMods.searchPlaceholder')" clearable style="width:200px" />
      </el-form-item>
      <el-form-item>
        <el-button :loading="refreshing" @click="refreshMods">{{ $t('common.refresh') }}</el-button>
      </el-form-item>
    </el-form>

    <el-alert type="info" :closable="false" style="margin-bottom:12px"
      :title="$t('instanceMods.loadTip')" />
    <el-alert v-if="missingSelected.length" type="warning" :closable="false" style="margin-bottom:12px"
      :title="$t('instanceMods.missingWarning', { n: missingSelected.length })" />

    <el-table :data="filtered" border stripe>
      <el-table-column prop="name" :label="$t('instanceMods.modName')" min-width="220" />
      <el-table-column prop="workshopId" :label="$t('instanceMods.workshopId')" width="130" />
      <el-table-column :label="$t('instanceMods.localStatus')" width="110">
        <template #default="{ row }">
          <el-tag v-if="row.localStatus === 'DOWNLOADED'" type="success" size="small">{{ $t('instanceMods.downloaded') }}</el-tag>
          <el-tag v-else type="danger" size="small">{{ $t('instanceMods.missing') }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column width="120" align="center">
        <template #header>
          <el-checkbox
            :model-value="allBoth"
            :indeterminate="someBoth && !allBoth"
            @change="toggleAllBoth"
          >
            {{ $t('instanceMods.bothLoad') }}
          </el-checkbox>
        </template>
        <template #default="{ row }">
          <el-checkbox v-model="row.both" @change="onBothChange(row)" />
        </template>
      </el-table-column>
      <el-table-column width="120" align="center">
        <template #header>
          <el-checkbox
            :model-value="allServer"
            :indeterminate="someServer && !allServer"
            @change="toggleAllServer"
          >
            {{ $t('instanceMods.serverOnlyLoad') }}
          </el-checkbox>
        </template>
        <template #default="{ row }">
          <el-checkbox v-model="row.serverOnly" @change="onServerChange(row)" />
        </template>
      </el-table-column>
    </el-table>

    <div class="summary muted" style="margin-top:12px">
      {{ $t('instanceMods.summary', { both: countBoth, server: countServer, none: countNone }) }}
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useI18n } from 'vue-i18n'
import client from '../api/http'

const { t } = useI18n({ useScope: 'global' })

const instances = ref([])
const rows = ref([])
const instanceId = ref(null)
const keyword = ref('')
const saving = ref(false)
const refreshing = ref(false)
const importingPreset = ref(false)
const presetUpload = ref()

// 当前选中实例的实例级权限（列表返回 myPerms）
const canManageMod = computed(() =>
  !!instances.value.find((i) => i.id === instanceId.value)?.myPerms?.canManageMod
)

const filtered = computed(() => {
  const k = keyword.value.trim().toLowerCase()
  if (!k) return rows.value
  return rows.value.filter(r =>
    (r.name || '').toLowerCase().includes(k) || (r.workshopId || '').includes(k)
  )
})

const countBoth = computed(() => rows.value.filter(r => r.both).length)
const countServer = computed(() => rows.value.filter(r => r.serverOnly).length)
const countNone = computed(() => rows.value.filter(r => !r.both && !r.serverOnly).length)

const allBoth = computed(() => rows.value.length > 0 && rows.value.every(r => r.both))
const someBoth = computed(() => rows.value.some(r => r.both))
const allServer = computed(() => rows.value.length > 0 && rows.value.every(r => r.serverOnly))
const someServer = computed(() => rows.value.some(r => r.serverOnly))

// 已勾选但本地目录缺失的模组（保存时提示，启动时后端强制拦截）
const missingSelected = computed(() =>
  rows.value.filter(r => (r.both || r.serverOnly) && r.localStatus !== 'DOWNLOADED')
)

function onBothChange(row) {
  if (row.both) row.serverOnly = false
}

function onServerChange(row) {
  if (row.serverOnly) row.both = false
}

function toggleAllBoth(val) {
  const target = filtered.value
  target.forEach(r => {
    r.both = !!val
    if (val) r.serverOnly = false
  })
}

function toggleAllServer(val) {
  const target = filtered.value
  target.forEach(r => {
    r.serverOnly = !!val
    if (val) r.both = false
  })
}

/** 重新从模组库拉取列表与本地下载状态，保留当前未保存的勾选。 */
async function refreshMods() {
  refreshing.value = true
  try {
    const data = await client.get('/mods')
    const selected = new Map(
      rows.value.filter(r => r.both || r.serverOnly).map(r => [r.id, r.both ? 'BOTH' : 'SERVER_ONLY'])
    )
    rows.value = data.map(m => {
      const load = selected.get(m.id)
      return {
        id: m.id,
        name: m.name,
        workshopId: m.workshopId,
        defaultLoadType: m.defaultLoadType || 'BOTH',
        localStatus: m.localStatus || 'MISSING',
        localPath: m.localPath || '',
        both: load === 'BOTH',
        serverOnly: load === 'SERVER_ONLY'
      }
    })
    return true
  } catch (e) {
    ElMessage.error(e.message)
    return false
  } finally {
    refreshing.value = false
  }
}

async function loadMeta() {
  try {
    instances.value = await client.get('/instances')
    await refreshMods()
    if (instances.value.length && !instanceId.value) {
      instanceId.value = instances.value[0].id
      await loadSelection()
    }
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function loadSelection() {
  if (!instanceId.value) return
  try {
    const bound = await client.get(`/instances/${instanceId.value}/mods`)
    const map = new Map()
    bound.forEach(b => map.set(b.modId, b.loadType))
    rows.value.forEach(r => {
      const loadType = map.get(r.id)
      r.both = loadType === 'BOTH'
      r.serverOnly = loadType === 'SERVER_ONLY'
    })
  } catch (e) {
    ElMessage.error(e.message)
  }
}

/** 导入 HTML 预设：缺失模组自动进入模组库，并按默认加载方式勾选。 */
async function importPreset({ file }) {
  if (!instanceId.value) return
  const fd = new FormData()
  fd.append('file', file)
  importingPreset.value = true
  try {
    const res = await client.post(`/instances/${instanceId.value}/mods/preset-import`, fd, {
      headers: { 'Content-Type': 'multipart/form-data' },
      timeout: 0
    })
    const ok = await refreshMods()
    if (!ok) return
    const imported = new Set((res.items || []).map(i => i.workshopId))
    rows.value.forEach(r => {
      if (!imported.has(r.workshopId)) return
      if (r.defaultLoadType === 'SERVER_ONLY') {
        r.serverOnly = true
        r.both = false
      } else {
        r.both = true
        r.serverOnly = false
      }
    })
    presetUpload.value?.clearFiles()
    ElMessage.success(t('instanceMods.presetImported', {
      created: res.createdCount,
      skipped: res.skippedCount,
      selected: imported.size
    }))
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    importingPreset.value = false
  }
}

async function save() {
  if (!instanceId.value) return
  saving.value = true
  try {
    const items = rows.value
      .filter(r => r.both || r.serverOnly)
      .map((r, idx) => ({
        modId: r.id,
        loadType: r.both ? 'BOTH' : 'SERVER_ONLY',
        loadOrder: idx
      }))
    await client.put(`/instances/${instanceId.value}/mods/load-list`, { items })
    try {
      const check = await client.get(`/instances/${instanceId.value}/mods/check`)
      if (check.ready) {
        ElMessage.success(t('instanceMods.saveSuccess'))
      } else {
        ElMessage.warning(t('instanceMods.savedWithMissing', { n: check.missing.length }))
      }
    } catch (e) {
      ElMessage.success(t('instanceMods.saveSuccess'))
    }
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    saving.value = false
  }
}

onMounted(loadMeta)
</script>

<style scoped>
.header-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

@media (max-width: 560px) {
  .header-actions {
    width: 100%;
  }
  .header-actions :deep(.el-upload) {
    flex: 1;
  }
  .header-actions :deep(.el-button) {
    width: 100%;
  }
}
</style>
