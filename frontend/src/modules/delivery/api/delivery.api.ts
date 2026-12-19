import { apiClient, isHttpApiMode } from '@/api'
import { createAuthenticatedChatAdapter, createAuthenticatedFetch } from '@/api/nexum-adapter'
import { resolveNexumBaseUrl } from '@/api/nexum-url'
import { Nexum } from 'nexum-ai/client'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import { translate } from '@/i18n'

export interface DeliveryApiResponse {
  material: { id: string; workspaceId: string; title: string; content: string }
  round: {
    id: string
    workspaceId: string
    materialId: string
    currentStage: string
    nexumSessionId: string | null
    nexumLastSequence: number
    version: number
  }
  artifacts: Array<{
    id: string
    stage: string
    version: number
    previousArtifactId: string | null
    status: string
    content: string
    reviewComment: string | null
    reviewedBy: string | null
    reviewedAt: string | null
  }>
  executions: Array<{
    id: string
    kind: string
    status: string
    command: string
    exitCode: number | null
    summary: string | null
    log: string | null
    deploymentPath: string | null
    healthCheckPassed: boolean
    startedAt: string | null
    finishedAt: string | null
  }>
}

export function createDeliveryApi(client = apiClient) {
  return {
    create(workspaceId: string, title: string, content: string) {
      return client.post<DeliveryApiResponse>(`/workspaces/${workspaceId}/deliveries`, { title, content })
    },
    snapshot(roundId: string) {
      return client.get<DeliveryApiResponse>(`/deliveries/${roundId}`)
    },
    latest(workspaceId: string) {
      return client.get<DeliveryApiResponse>(`/workspaces/${workspaceId}/deliveries/latest`)
    },
    generate(roundId: string, stage: string, content: string) {
      return client.post<DeliveryApiResponse>(`/deliveries/${roundId}/artifacts`, { stage, content })
    },
    review(roundId: string, stage: string, version: number, approved: boolean, comment?: string) {
      return client.post<DeliveryApiResponse>(`/deliveries/${roundId}/artifacts/${stage}/review`, {
        version,
        approved,
        comment,
      })
    },
    runTests(roundId: string) {
      return client.post<DeliveryApiResponse>(`/deliveries/${roundId}/testing/run`)
    },
    deploy(roundId: string) {
      return client.post<DeliveryApiResponse>(`/deliveries/${roundId}/deployment/run`)
    },
    bindNexumSession(roundId: string, sessionId: string) {
      return client.post<DeliveryApiResponse>(`/deliveries/${roundId}/nexum-session`, { sessionId })
    },
  }
}

export const deliveryApi = createDeliveryApi()

export function createDeliveryNexumAdapter(roundId: string): ChatProtocolAdapter {
  const baseUrl = deliveryNexumBridgeUrl(roundId)
  const authenticatedFetch = createAuthenticatedFetch()
  const client = Nexum.make({ baseUrl, fetch: authenticatedFetch })
  const adapter = createAuthenticatedChatAdapter(baseUrl)
  return {
    ...adapter,
    sendMessage: async (input) => {
      await client.experimental.nexum.session.prompt({
        ...input,
        idempotencyKey: typeof globalThis.crypto?.randomUUID === 'function'
          ? globalThis.crypto.randomUUID()
          : `delivery-message-${Date.now()}`,
      })
    },
  }
}

export async function createAndBindDeliverySession(
  roundId: string,
  workspaceId: string,
): Promise<{ sessionId: string; adapter: ChatProtocolAdapter }> {
  if (!isHttpApiMode) throw new Error('DELIVERY_API_MODE_REQUIRED')
  const baseUrl = deliveryNexumBridgeUrl(roundId)
  const authenticatedFetch = createAuthenticatedFetch()
  const client = Nexum.make({ baseUrl, fetch: authenticatedFetch })
  const response = await client.experimental.nexum.session.create({
    // Spring bridge replaces this client value with its server-owned workspace path.
    directory: workspaceId,
    name: translate('dl.sessionName'),
    mode: 'build',
  })
  await deliveryApi.bindNexumSession(roundId, response.data.id)
  return {
    sessionId: response.data.id,
    adapter: createAuthenticatedChatAdapter(baseUrl),
  }
}

export function deliveryNexumBridgeUrl(roundId: string): string {
  return resolveNexumBaseUrl(`/api/v1/deliveries/${encodeURIComponent(String(roundId))}/nexum`)
}
