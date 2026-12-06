<script setup lang="ts">
import { useRoute } from 'vue-router'
import WorkspaceVersionTimeline from '../components/WorkspaceVersionTimeline.vue'

const route = useRoute()
</script>

<template>
  <WorkspaceVersionTimeline :workspace-id="String(route.params.id)" />
</template>
