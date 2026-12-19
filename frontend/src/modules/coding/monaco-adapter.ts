import type * as Monaco from 'monaco-editor/editor/editor.api'

/**
 * Monaco 编辑器句柄，仅暴露工作区编辑器用到的最小能力，便于在 happy-dom 中整体 mock。
 */
export interface CodeEditorHandle {
  setValue(value: string): void
  getValue(): string
  setLanguage(language: string): void
  setReadOnly(readOnly: boolean): void
  focus(): void
  layout(): void
  dispose(): void
}

export interface CodeEditorOptions {
  value: string
  language: string
  readOnly?: boolean
  onChange: (value: string) => void
}

type MonacoApi = typeof Monaco

const DARK_THEME_NAME = 'nexum-workspace-dark'

let monacoPromise: Promise<MonacoApi> | null = null

/**
 * 动态加载 Monaco：只注册主 editor worker（不使用 vite-plugin-monaco-editor），
 * 编辑器能力取 esm/vs/features/register.all（行号、折叠、查找替换等核心 feature），
 * 语言只引入本项目用到的 monarch 语法（不做浏览器内 TS/Java 编译，不引入 ts/java/json
 * 等语言服务 worker，JSON 复用 javascript 语法高亮）。随 coding 路由懒加载，
 * 保持初始入口体积不增。
 * @return Monaco API
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
export function loadMonaco(): Promise<MonacoApi> {
  if (!monacoPromise) {
    monacoPromise = Promise.all([
      import('monaco-editor/editor/editor.api'),
      import('monaco-editor/features/register.all'),
      import('monaco-editor/languages/definitions/typescript/register'),
      import('monaco-editor/languages/definitions/javascript/register'),
      import('monaco-editor/languages/definitions/html/register'),
      import('monaco-editor/languages/definitions/java/register'),
      import('monaco-editor/languages/definitions/markdown/register'),
      import('monaco-editor/languages/definitions/yaml/register'),
      import('monaco-editor/languages/definitions/shell/register'),
    ]).then(async ([monaco]) => {
      const { default: EditorWorker } = await import('monaco-editor/editor/editor.worker?worker')
      ;(globalThis as { MonacoEnvironment?: unknown }).MonacoEnvironment = { getWorker: () => new EditorWorker() }
      monaco.editor.defineTheme(DARK_THEME_NAME, {
        base: 'vs-dark',
        inherit: true,
        rules: [],
        colors: { 'editor.background': '#14161c' },
      })
      return monaco
    })
  }
  return monacoPromise
}

/**
 * 在容器内创建 Monaco 编辑器实例：行号、代码折叠、查找替换、深色主题与最小化缩略图。
 * @param container 编辑器挂载节点
 * @param options 初始内容与回调
 * @return 编辑器句柄
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
export async function createCodeEditor(container: HTMLElement, options: CodeEditorOptions): Promise<CodeEditorHandle> {
  const monaco = await loadMonaco()
  let applyingExternalValue = false
  const editor = monaco.editor.create(container, {
    value: options.value,
    language: options.language,
    theme: DARK_THEME_NAME,
    readOnly: options.readOnly ?? false,
    lineNumbers: 'on',
    folding: true,
    find: { addExtraSpaceOnTop: false },
    minimap: { enabled: true, maxColumn: 48, renderCharacters: false },
    fontSize: 12.5,
    tabSize: 2,
    automaticLayout: true,
    scrollBeyondLastLine: false,
  })
  const model = editor.getModel()
  const changeSubscription = model?.onDidChangeContent(() => {
    if (applyingExternalValue) return
    options.onChange(editor.getValue())
  })
  return {
    setValue(value: string) {
      if (editor.getValue() === value) return
      applyingExternalValue = true
      editor.setValue(value)
      applyingExternalValue = false
    },
    getValue: () => editor.getValue(),
    setLanguage(language: string) {
      if (model) monaco.editor.setModelLanguage(model, language)
    },
    setReadOnly(readOnly: boolean) {
      editor.updateOptions({ readOnly })
    },
    focus: () => editor.focus(),
    layout: () => editor.layout(),
    dispose() {
      changeSubscription?.dispose()
      editor.dispose()
      // editor.create 创建的 TextModel 不会随 editor 释放，需显式 dispose 避免泄漏
      model?.dispose()
    },
  }
}
