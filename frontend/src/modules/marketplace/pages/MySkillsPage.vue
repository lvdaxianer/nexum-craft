<script setup lang="ts">
import MySkillsPanel from '../components/MySkillsPanel.vue'
</script>

<template>
  <section class="resource-view" data-testid="my-skills-page">
    <MySkillsPanel />
  </section>
</template>

<style lang="scss" scoped>
.resource-view { display: grid; gap: 1rem; }
</style>
