<script setup lang="ts">
import { useOrganizationStore } from '../stores/organization.store'
import { ElButton } from 'element-plus'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'

const store = useOrganizationStore()
const emit = defineEmits<{ configure: [roleId: string] }>()
</script>

<template>
  <div v-if="store.roleState.length" class="role-grid">
    <article v-for="role in store.roleState" :key="role.id" class="role-card">
      <span class="role-card__accent" :style="{ background: role.accent }" aria-hidden="true"></span>
      <div class="role-card__body">
        <strong>{{ role.name }}</strong>
        <span>{{ role.scope }} · {{ role.permissionCount }} 项权限</span>
        <small>{{ role.memberCount }} 位成员</small>
      </div>
      <ElButton class="role-card__action" text :aria-label="`配置${role.name}`" @click="emit('configure', role.id)">配置</ElButton>
    </article>
  </div>
  <ListSkeleton v-else-if="store.isRefreshing" variant="card" :count="4" />
  <div v-else class="role-empty" role="status">
    <strong>暂无可用角色</strong>
    <span>当前组织还没有配置角色。</span>
  </div>
</template>

<style lang="scss" scoped>
.role-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 0.6rem;
}

.role-card {
  display: grid;
  grid-template-columns: 0.35rem minmax(0, 1fr) auto;
  gap: 0.7rem;
  min-width: 0;
  padding: 0.8rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface);
}

.role-card__accent {
  width: 0.35rem;
  min-height: 2.5rem;
  border-radius: var(--radius-pill);
}

.role-card__body {
  display: grid;
  min-width: 0;
  gap: 0.2rem;
}

.role-card__body strong {
  overflow: hidden;
  color: var(--color-text-primary);
  font-size: 0.78rem;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.role-card__body span,
.role-card__body small {
  color: var(--color-text-muted);
  font-size: 0.65rem;
}

.role-card__action {
  align-self: start;
  border: 0;
  background: transparent;
  color: var(--color-text-secondary);
  cursor: pointer;
  font-size: 0.68rem;
}

.role-card__action:hover {
  color: var(--color-accent);
}

.role-empty {
  display: grid;
  place-items: center;
  gap: 0.4rem;
  min-height: 8rem;
  color: var(--color-text-muted);
  font-size: 0.72rem;
  text-align: center;
}

.role-empty strong {
  color: var(--color-text-primary);
}

@media (max-width: 56rem) {
  .role-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 40rem) {
  .role-grid {
    grid-template-columns: 1fr;
  }
}
</style>
