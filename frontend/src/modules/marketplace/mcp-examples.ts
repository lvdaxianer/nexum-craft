export interface McpExamplePreset {
  id: string
  tab: string
  format: 'JSON' | 'YAML'
  filename: string
  note: string
  content: string
}

export function buildMcpExamples(t: (key: string) => string): McpExamplePreset[] {
  return [
    {
      id: 'playwright-headless',
      tab: t('mk.mcpEx1Tab'),
      format: 'JSON',
      filename: 'playwright-browser.json',
      note: t('mk.mcpEx1Note'),
      content: JSON.stringify({
        name: t('mk.mcpEx1ServerName'),
        description: t('mk.mcpEx1ServerDesc'),
        transport: 'STDIO',
        command: 'npx',
        args: ['-y', '@playwright/mcp@latest', '--headless'],
        env: {},
      }, null, 2),
    },
    {
      id: 'playwright-cdp',
      tab: t('mk.mcpEx2Tab'),
      format: 'JSON',
      filename: 'chrome-cdp.json',
      note: t('mk.mcpEx2Note'),
      content: JSON.stringify({
        name: t('mk.mcpEx1ServerName'),
        description: t('mk.mcpEx2ServerDesc'),
        transport: 'STDIO',
        command: 'npx',
        args: ['-y', '@playwright/mcp@latest', '--cdp-endpoint=http://127.0.0.1:9222'],
        env: {},
      }, null, 2),
    },
    {
      id: 'stdio-env-yaml',
      tab: t('mk.mcpEx3Tab'),
      format: 'YAML',
      filename: 'github-mcp.yaml',
      note: t('mk.mcpEx3Note'),
      content: [
        `name: ${t('mk.mcpEx3ServerName')}`,
        `description: ${t('mk.mcpEx3ServerDesc')}`,
        'transport: stdio',
        'command: docker',
        'args:',
        '  - run',
        '  - -i',
        '  - --rm',
        '  - -e',
        '  - GITHUB_PERSONAL_ACCESS_TOKEN',
        '  - ghcr.io/github/github-mcp-server',
        'env:',
        "  GITHUB_PERSONAL_ACCESS_TOKEN: '${GITHUB_TOKEN}'",
      ].join('\n'),
    },
    {
      id: 'remote-http',
      tab: t('mk.mcpEx4Tab'),
      format: 'JSON',
      filename: 'remote-http-mcp.json',
      note: t('mk.mcpEx4Note'),
      content: JSON.stringify({
        name: t('mk.mcpEx4ServerName'),
        description: t('mk.mcpEx4ServerDesc'),
        transport: 'HTTP',
        url: 'https://mcp.example.com/sse',
        headers: { Authorization: '${MCP_TOKEN}' },
      }, null, 2),
    },
  ]
}
