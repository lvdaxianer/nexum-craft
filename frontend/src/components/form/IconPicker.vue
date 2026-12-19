<script setup lang="ts">
import { computed } from 'vue'
import { ElTooltip } from 'element-plus'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface IconOption {
  value: string
  label: string
}

const PRESET_ICONS: IconOption[] = [
  { value: '✦', get label() { return t('cp.iconGeneral') } },
  { value: '🏗️', get label() { return t('cp.iconArch') } },
  { value: '📐', get label() { return t('cp.iconSolution') } },
  { value: '🔍', get label() { return t('pj.useCodeAnalysis') } },
  { value: '🚀', get label() { return t('pj.scenarioDelivery') } },
  { value: '💬', get label() { return t('cp.iconQa') } },
  { value: '📝', get label() { return t('pj.useDocWriting') } },
  { value: '🧪', get label() { return t('pj.usePrototype') } },
  { value: '📊', get label() { return t('pj.useDataAnalysis') } },
  { value: '🛡️', get label() { return t('cp.iconSecurity') } },
  { value: '🐛', get label() { return t('cp.iconBug') } },
  { value: '🎨', get label() { return t('cp.iconUi') } },
  { value: '⚙️', get label() { return t('cp.iconOps') } },
  { value: '🧩', get label() { return t('cp.iconCombo') } },
  { value: '🛠️', get label() { return t('pj.useSkillWorkshop') } },
  { value: '⏱️', get label() { return t('cp.iconScheduled') } },
  { value: '📦', get label() { return t('cp.iconRelease') } },
  { value: '💡', get label() { return t('cp.iconIdea') } },
]

const props = withDefaults(defineProps<{ modelValue: string; disabled?: boolean }>(), { disabled: false })
const emit = defineEmits<{ 'update:modelValue': [value: string] }>()

const isCustomValue = computed(() => Boolean(props.modelValue) && !PRESET_ICONS.some((item) => item.value === props.modelValue))
const selectedLabel = computed(() => PRESET_ICONS.find((item) => item.value === props.modelValue)?.label ?? (props.modelValue ? t('cp.customIcon') : t('cp.notSelected')))
</script>

<template>
  <div class="icon-picker" data-testid="icon-picker">
    <div class="icon-picker__grid" role="group" :aria-label="t('cp.pickIconAria')">
      <ElTooltip v-for="option in PRESET_ICONS" :key="option.value" :content="option.label" :show-after="250" placement="top">
        <button
          type="button"
          class="icon-picker__option"
          :class="{ 'icon-picker__option--active': modelValue === option.value }"
          :aria-label="option.label"
          :aria-pressed="modelValue === option.value"
          :disabled="disabled"
          :data-testid="`icon-option-${option.label}`"
          @click="emit('update:modelValue', option.value)"
        >{{ option.value }}</button>
      </ElTooltip>
      <ElTooltip v-if="isCustomValue" :content="t('cp.customIcon')" :show-after="250" placement="top">
        <button
          type="button"
          class="icon-picker__option icon-picker__option--active"
          :aria-label="t('cp.customIcon')"
          aria-pressed="true"
          :disabled="disabled"
          data-testid="icon-option-custom"
          @click="emit('update:modelValue', modelValue)"
        >{{ modelValue }}</button>
      </ElTooltip>
    </div>
    <p class="icon-picker__hint">
      <span v-if="modelValue" class="icon-picker__preview" aria-hidden="true">{{ modelValue }}</span>
      <span>{{ t('cp.selectedPrefix') }}{{ selectedLabel }}{{ t('cp.selectedSuffix') }}</span>
    </p>
  </div>
</template>

<style lang="scss" scoped>
.icon-picker { display: grid; gap: .45rem; width: 100%; padding: .55rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface-inset); }
.icon-picker__grid { display: grid; grid-template-columns: repeat(9, minmax(0, 1fr)); gap: .3rem; }
.icon-picker__option { display: grid; aspect-ratio: 1; min-height: 2rem; place-items: center; padding: 0; border: 1px solid transparent; border-radius: var(--radius-sm); background: transparent; font-size: 1.05rem; line-height: 1; cursor: pointer; transition: border-color 140ms ease, background 140ms ease, box-shadow 140ms ease; }
.icon-picker__option:hover:not(:disabled) { border-color: var(--color-accent-line); background: var(--color-surface); }
.icon-picker__option--active { border-color: var(--color-accent); background: var(--color-surface); box-shadow: 0 0 0 2px var(--color-accent-soft-strong); }
.icon-picker__option:disabled { cursor: not-allowed; opacity: .5; }
.icon-picker__hint { display: flex; align-items: center; gap: .4rem; margin: 0; padding-top: .4rem; border-top: 1px dashed var(--color-border); color: var(--color-text-muted); font-size: .68rem; }
.icon-picker__preview { display: grid; width: 1.35rem; height: 1.35rem; place-items: center; border-radius: var(--radius-sm); background: var(--color-surface); font-size: .8rem; }
@media (max-width: 40rem) { .icon-picker__grid { grid-template-columns: repeat(6, minmax(0, 1fr)); } }
</style>
