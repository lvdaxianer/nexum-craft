import { describe, expect, test } from "bun:test"
import type {
  ModelChunk,
  ModelMessage,
  ModelPort,
  ModelPrompt,
  NexumGoal,
  NexumModelConfigStore,
} from "nexum-ai/core"
import { createDeliveryGoalVerifier } from "../src/goal-verifier"

const goal: NexumGoal = {
  goalID: "goal-1",
  sessionID: "session-1",
  objective: "完成用户登录功能并补充测试",
  successCriteria: ["登录接口可用", "单元测试通过"],
  status: "active",
  createdAt: "2026-12-26T00:00:00.000Z",
  updatedAt: "2026-12-26T00:00:00.000Z",
}

const modelConfig = {
  get: async () => undefined,
} as unknown as NexumModelConfigStore

/**
 * 创建按脚本产出 chunk 或抛错的模型端口。
 *
 * @param run 模型调用实现
 * @returns 模型端口与捕获的 Prompt 列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function createModelStub(run: (input: ModelPrompt) => AsyncGenerator<ModelChunk>) {
  const prompts: ModelPrompt[] = []
  const model: ModelPort = {
    prompt: (input) => {
      prompts.push(input)
      return run(input)
    },
  }
  return { model, prompts }
}

/**
 * 创建一次性文本 chunk 生成器。
 *
 * @param text 输出文本
 * @returns 模型 chunk 生成器
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
async function* textChunks(text: string): AsyncGenerator<ModelChunk> {
  yield { type: "text", content: text }
}

/**
 * 创建仅抛错的模型流。
 *
 * @param message 错误消息
 * @returns 模型端口
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function createThrowingModel(message: string): ModelPort {
  return {
    async *prompt() {
      throw new Error(message)
    },
  }
}

/**
 * 构造验收调用输入。
 *
 * @param signal 外部取消信号
 * @returns 验收器 verify 入参
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function verifyInput(signal = new AbortController().signal) {
  const messages: ModelMessage[] = [
    { role: "system", content: "INTERNAL_SYSTEM_SECRET" },
    { role: "user", content: "请实现登录" },
    { role: "assistant", content: "已完成实现并运行测试" },
  ]
  return { goal, sessionID: goal.sessionID, executionID: "exec-1", messages, signal }
}

describe("delivery goal verifier", () => {
  test("passes a verified goal from fenced JSON with bounded context", async () => {
    const stub = createModelStub(() => textChunks(
      '```json\n{"status":"passed","summary":"登录与测试均已完成","evidence":["mvn test 通过"]}\n```',
    ))
    const verifier = createDeliveryGoalVerifier({ modelConfig, modelPort: stub.model })

    const result = await verifier.verify(verifyInput())
    expect(result.status).toBe("passed")
    expect(result.summary).toBe("登录与测试均已完成")
    expect(result.evidence).toEqual(["mvn test 通过"])
    expect(stub.prompts).toHaveLength(1)
    const prompt = stub.prompts[0]!
    expect(prompt.toolChoice).toBe("none")
    expect(prompt.text).toContain(goal.objective)
    expect(prompt.text).toContain("登录接口可用")
    const serialized = JSON.stringify(prompt.messages)
    expect(serialized).not.toContain("INTERNAL_SYSTEM_SECRET")
    expect(serialized).toContain("已完成实现并运行测试")
  })

  test("passes through incomplete and explicit failed verdicts", async () => {
    const incompleteStub = createModelStub(() => textChunks('{"status":"incomplete","summary":"还缺集成测试"}'))
    const incomplete = createDeliveryGoalVerifier({ modelConfig, modelPort: incompleteStub.model })
    const incompleteResult = await incomplete.verify(verifyInput())
    expect(incompleteResult.status).toBe("incomplete")
    expect(incompleteResult.summary).toContain("还缺集成测试")

    const failedStub = createModelStub(() => textChunks('{"status":"failed","summary":"目标条件无法满足"}'))
    const failed = createDeliveryGoalVerifier({ modelConfig, modelPort: failedStub.model })
    const failedResult = await failed.verify(verifyInput())
    expect(failedResult).toMatchObject({ status: "failed", recoverable: false })
  })

  test("returns bounded incomplete recovery on malformed JSON or model error", async () => {
    const malformed = createDeliveryGoalVerifier({
      modelConfig,
      modelPort: createModelStub(() => textChunks("我无法输出 JSON")).model,
    })
    await expect(malformed.verify(verifyInput())).resolves.toMatchObject({
      status: "incomplete",
      recoverable: true,
    })

    const failedCall = createDeliveryGoalVerifier({
      modelConfig,
      modelPort: createThrowingModel("provider 502"),
    })
    await expect(failedCall.verify(verifyInput())).resolves.toMatchObject({
      status: "incomplete",
      recoverable: true,
    })
  })

  test("rethrows caller cancellation instead of returning incomplete", async () => {
    const controller = new AbortController()
    const model: ModelPort = {
      async *prompt(input) {
        await new Promise((resolve) => {
          input.signal?.addEventListener("abort", () => resolve(undefined), { once: true })
          setTimeout(() => controller.abort(), 5)
          if (input.signal?.aborted) resolve(undefined)
        })
        throw new Error("operation aborted")
      },
    }
    const verifier = createDeliveryGoalVerifier({ modelConfig, modelPort: model })
    await expect(verifier.verify(verifyInput(controller.signal))).rejects.toThrow("aborted")

    const preAborted = new AbortController()
    preAborted.abort()
    await expect(verifier.verify(verifyInput(preAborted.signal))).rejects.toBeDefined()
  })

  test("converts an internal timeout into bounded incomplete recovery", async () => {
    const hangingModel: ModelPort = {
      async *prompt(input) {
        await new Promise((resolve) => {
          input.signal?.addEventListener("abort", () => resolve(undefined), { once: true })
        })
        throw new Error("timed out")
      },
    }
    const verifier = createDeliveryGoalVerifier({
      modelConfig,
      modelPort: hangingModel,
      timeoutMs: 50,
    })
    const result = await verifier.verify(verifyInput())
    expect(result).toMatchObject({ status: "incomplete", recoverable: true })
  })
})
