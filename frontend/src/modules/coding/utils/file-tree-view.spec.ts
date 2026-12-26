import { describe, expect, it } from 'vitest'
import type { FileTreeNode } from '../stores/coding.store'
import {
  buildCompactFileTree,
  collectFolderPaths,
  filterFileTreeView,
  findAncestorFolderPaths,
} from './file-tree-view'

function folder(name: string, path: string, children: FileTreeNode[]): FileTreeNode {
  return { id: `dir:${path}`, name, path, kind: 'folder', children }
}

function file(name: string, path: string, binary = false): FileTreeNode {
  return { id: `file:${path}`, name, path, kind: 'file', language: 'plaintext', binary, saveStatus: 'saved', children: [] }
}

describe('file-tree-view compact model', () => {
  it('merges single-child folder chains into one display label with deepest real path and id', () => {
    const tree: FileTreeNode[] = [
      folder('git', 'git', [
        folder('scene-editor', 'git/scene-editor', [
          folder('modules', 'git/scene-editor/modules', [
            folder('app', 'git/scene-editor/modules/app', [
              file('a.ts', 'git/scene-editor/modules/app/a.ts'),
            ]),
          ]),
        ]),
      ]),
    ]

    const compact = buildCompactFileTree(tree)

    expect(compact).toHaveLength(1)
    expect(compact[0]?.displayName).toBe('git / scene-editor / modules / app')
    expect(compact[0]?.name).toBe('app')
    expect(compact[0]?.path).toBe('git/scene-editor/modules/app')
    expect(compact[0]?.id).toBe('dir:git/scene-editor/modules/app')
    expect(compact[0]?.children.map((node) => node.displayName)).toEqual(['a.ts'])
  })

  it('stops merging at folders with multiple children or direct files and does not mutate source tree', () => {
    const source = [
      folder('git', 'git', [
        folder('scene-editor', 'git/scene-editor', [
          folder('modules', 'git/scene-editor/modules', [file('index.ts', 'git/scene-editor/modules/index.ts')]),
          file('readme.md', 'git/scene-editor/readme.md'),
        ]),
      ]),
      file('root.md', 'root.md'),
    ]
    const before = JSON.stringify(source)

    const compact = buildCompactFileTree(source)

    expect(JSON.stringify(source)).toBe(before)
    expect(compact).toHaveLength(2)
    expect(compact[0]?.displayName).toBe('git / scene-editor')
    expect(compact[0]?.path).toBe('git/scene-editor')
    expect(compact[0]?.children.map((node) => node.displayName)).toEqual(['modules', 'readme.md'])
    expect(compact[0]?.children[0]?.displayName).toBe('modules')
    expect(compact[0]?.children[0]?.children.map((node) => node.displayName)).toEqual(['index.ts'])
  })

  it('filters compact view by name or full path and collects folder paths', () => {
    const compact = buildCompactFileTree([
      folder('git', 'git', [file('readme.md', 'git/readme.md'), file('main.ts', 'git/src/main.ts')]),
      folder('artifacts', 'artifacts', [file('notes.md', 'artifacts/notes.md')]),
    ])

    const matched = filterFileTreeView(compact, 'readme')

    expect(matched).toHaveLength(1)
    expect(collectFolderPaths(matched)).toEqual(['git'])
    expect(filterFileTreeView(compact, 'artifacts')).toHaveLength(1)
    expect(filterFileTreeView(compact, 'missing-keyword')).toEqual([])
  })

  it('computes ancestor folder paths without including the file name itself', () => {
    expect(findAncestorFolderPaths('git/scene-editor/modules/a.ts')).toEqual([
      'git', 'git/scene-editor', 'git/scene-editor/modules',
    ])
    expect(findAncestorFolderPaths('root.md')).toEqual([])
  })
})
