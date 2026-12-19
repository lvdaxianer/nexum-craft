<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { ElCheckbox, ElCheckboxGroup, ElEmpty, ElInput, ElTag, ElTree, type TreeInstance, type TreeNodeData } from 'element-plus'
import type { PermissionRecord } from '../api'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface PermissionTreeNode {
  id: string
  label: string
  kind: 'group' | 'permission'
  disabled?: boolean
  permissionId?: string
  children?: PermissionTreeNode[]
}

const props = withDefaults(defineProps<{
  modelValue: string[]
  permissions: PermissionRecord[]
  disabled?: boolean
}>(), {
  modelValue: () => [],
  permissions: () => [],
  disabled: false,
})

const emit = defineEmits<{ 'update:modelValue': [permissionIds: string[]] }>()
const treeRef = ref<TreeInstance>()
const keyword = ref('')

const menuPermissions = computed(() => props.permissions.filter((permission) => permission.type === 'MENU'))
const actionPermissions = computed(() => props.permissions.filter((permission) => permission.type === 'ACTION'))
const menuPermissionIds = computed(() => new Set(menuPermissions.value.map((permission) => permission.id)))
const actionPermissionIds = computed(() => new Set(actionPermissions.value.map((permission) => permission.id)))

const menuTree = computed<PermissionTreeNode[]>(() => {
  const groups = new Map<string, PermissionTreeNode>()
  for (const permission of menuPermissions.value) {
    const groupId = `menu-group:${permission.groupCode || 'other'}`
    const group = groups.get(groupId) ?? {
      id: groupId,
      label: permission.groupName || t('org.menuPermFallback'),
      kind: 'group',
      disabled: props.disabled,
      children: [],
    }
    group.children?.push({ id: permission.id, label: permission.name, kind: 'permission', permissionId: permission.id, disabled: props.disabled })
    groups.set(groupId, group)
  }
  return [...groups.values()]
})

const actionGroups = computed(() => {
  const groups = new Map<string, { label: string; permissions: PermissionRecord[] }>()
  for (const permission of actionPermissions.value) {
    const label = permission.groupName || t('org.actionPermFallback')
    const group = groups.get(label) ?? { label, permissions: [] }
    group.permissions.push(permission)
    groups.set(label, group)
  }
  return [...groups.values()]
})

const selectedActionIds = computed(() => props.modelValue.filter((id) => actionPermissionIds.value.has(id)))
const selectedCount = computed(() => new Set(props.modelValue).size)

const visibleMenuTree = computed<PermissionTreeNode[]>(() => {
  const query = keyword.value.trim().toLowerCase()
  if (!query) return menuTree.value
  return menuTree.value
    .map((group) => {
      if (group.label.toLowerCase().includes(query)) return group
      const children = group.children?.filter((child) => child.label.toLowerCase().includes(query))
      return children?.length ? { ...group, children } : null
    })
    .filter((group): group is PermissionTreeNode => Boolean(group))
})

function highlightSegments(label: string) {
  const query = keyword.value.trim().toLowerCase()
  const segments: Array<{ text: string; matched: boolean }> = []
  if (!query) return [...segments, { text: label, matched: false }]
  const lower = label.toLowerCase()
  let index = 0
  while (index < label.length) {
    const hit = lower.indexOf(query, index)
    if (hit === -1) {
      segments.push({ text: label.slice(index), matched: false })
      break
    }
    if (hit > index) segments.push({ text: label.slice(index, hit), matched: false })
    segments.push({ text: label.slice(hit, hit + query.length), matched: true })
    index = hit + query.length
  }
  return segments
}

function selectedMenuIds() {
  const checkedKeys = treeRef.value?.getCheckedKeys(true).map(String) ?? props.modelValue
  return [...new Set(checkedKeys.filter((id) => menuPermissionIds.value.has(id)))]
}

function emitSelection(menuIds: string[], actionIds: string[]) {
  emit('update:modelValue', [...new Set([...menuIds, ...actionIds])])
}

function handleMenuCheck(_data: TreeNodeData, checkedState: { checkedKeys: Array<string | number> }) {
  const checkedMenuIds = checkedState.checkedKeys.map(String).filter((id) => menuPermissionIds.value.has(id))
  emitSelection(checkedMenuIds, selectedActionIds.value)
}

function handleActionChange(value: Array<string | number>) {
  emitSelection(selectedMenuIds(), value.map(String).filter((id) => actionPermissionIds.value.has(id)))
}

async function syncTreeSelection() {
  await nextTick()
  treeRef.value?.setCheckedKeys(props.modelValue.filter((id) => menuPermissionIds.value.has(id)))
}

watch(() => props.modelValue, () => { void syncTreeSelection() }, { deep: true, immediate: true })
watch([menuTree, visibleMenuTree], () => { void syncTreeSelection() }, { immediate: true })
</script>

<template>
  <div class="role-permission-selector" data-testid="role-permission-selector">
    <div class="role-permission-selector__toolbar">
      <div>
        <strong>{{ t('org.permScopeTitle') }}</strong>
        <span>{{ t('org.permScopeHint') }}</span>
      </div>
      <ElTag size="small" type="success">{{ t('org.selectedCount', { n: selectedCount }) }}</ElTag>
    </div>

    <ElInput v-model="keyword" clearable :placeholder="t('org.searchPerm')" :aria-label="t('org.searchPermAria')" :disabled="disabled" />

    <div class="role-permission-selector__sections">
      <section class="permission-section" aria-labelledby="menu-permission-title">
        <div class="permission-section__heading">
          <div>
            <h3 id="menu-permission-title">{{ t('org.menuPermTitle') }}</h3>
            <p>{{ t('org.menuPermHint') }}</p>
          </div>
        </div>
        <ElTree
          v-if="visibleMenuTree.length"
          ref="treeRef"
          data-testid="role-permission-tree"
          :data="visibleMenuTree"
          node-key="id"
          :props="{ label: 'label', children: 'children', disabled: 'disabled' }"
          show-checkbox
          default-expand-all
          :check-strictly="false"
          :check-on-click-node="false"
          :expand-on-click-node="false"
          @check="handleMenuCheck"
        >
          <template #default="{ data }">
            <span class="permission-node">
              <span>
                <template v-if="keyword.trim()">
                  <mark
                    v-for="(segment, index) in highlightSegments(String(data.label ?? ''))"
                    :key="index"
                    :class="{ 'permission-node__match': segment.matched }"
                  >{{ segment.text }}</mark>
                </template>
                <template v-else>{{ data.label }}</template>
              </span>
              <small v-if="data.kind === 'group'">{{ t('org.group') }}</small>
            </span>
          </template>
        </ElTree>
        <p v-else-if="keyword.trim()" class="permission-section__empty" data-testid="role-permission-search-empty">
          {{ t('org.noPermMatch', { keyword: keyword.trim() }) }}
        </p>
        <ElEmpty v-else :description="t('org.noMenuPerm')" :image-size="56" />
      </section>

      <section class="permission-section" aria-labelledby="action-permission-title" data-testid="role-action-permissions">
        <div class="permission-section__heading">
          <div>
            <h3 id="action-permission-title">{{ t('org.actionPermTitle') }}</h3>
            <p>{{ t('org.actionPermHint') }}</p>
          </div>
        </div>
        <ElCheckboxGroup :model-value="selectedActionIds" @update:model-value="handleActionChange">
          <div v-for="group in actionGroups" :key="group.label" class="action-permission-group">
            <span class="action-permission-group__label">{{ group.label }}</span>
            <ElCheckbox v-for="permission in group.permissions" :key="permission.id" :value="permission.id" :disabled="disabled">
              <span>{{ permission.name }}</span>
              <small>{{ permission.code }}</small>
            </ElCheckbox>
          </div>
          <ElEmpty v-if="!actionGroups.length" :description="t('org.noActionPerm')" :image-size="56" />
        </ElCheckboxGroup>
      </section>
    </div>
  </div>
</template>

<style lang="scss" scoped>
.role-permission-selector {
  display: grid;
  gap: 0.65rem;
  width: 100%;
}

.role-permission-selector__toolbar,
.permission-section__heading {
  display: flex;
  align-items: start;
  justify-content: space-between;
  gap: 0.75rem;
}

.role-permission-selector__toolbar strong,
.permission-section__heading h3 {
  display: block;
  margin: 0;
  color: var(--color-text-primary);
  font-size: 0.8rem;
}

.role-permission-selector__toolbar span,
.permission-section__heading p {
  display: block;
  margin: 0.2rem 0 0;
  color: var(--color-text-muted);
  font-size: 0.68rem;
  line-height: 1.4;
}

.role-permission-selector__sections {
  display: grid;
  gap: 0.7rem;
}

.permission-section {
  min-width: 0;
  padding: 0.7rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface-inset);
}

.permission-section__heading {
  margin-bottom: 0.45rem;
}

.permission-section :deep(.el-tree) {
  --el-tree-node-content-height: 2rem;
  --el-tree-node-hover-bg-color: var(--color-fill-subtle);
  background: transparent;
  color: var(--color-text-secondary);
}

.permission-section :deep(.el-tree-node__content) {
  border-radius: var(--radius-sm);
}

.permission-node,
.action-permission-group :deep(.el-checkbox__label) {
  display: inline-flex;
  align-items: baseline;
  gap: 0.4rem;
  color: var(--color-text-primary);
  font-size: 0.76rem;
}

.permission-node mark {
  padding: 0;
  background: transparent;
  color: inherit;
}

.permission-node mark.permission-node__match {
  border-radius: 2px;
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-weight: 600;
}

.permission-section__empty {
  margin: 0.3rem 0 0;
  color: var(--color-text-muted);
  font-size: 0.7rem;
}

.permission-node small,
.action-permission-group small {
  color: var(--color-text-muted);
  font-size: 0.65rem;
}

.action-permission-group {
  display: grid;
  gap: 0.25rem;
  padding: 0.3rem 0;
}

.action-permission-group + .action-permission-group {
  border-top: 1px solid var(--color-border);
}

.action-permission-group__label {
  color: var(--color-text-muted);
  font-size: 0.68rem;
  font-weight: 700;
}

.action-permission-group :deep(.el-checkbox) {
  margin-right: 0;
}
</style>
