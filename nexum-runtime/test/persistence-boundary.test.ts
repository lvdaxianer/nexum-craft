import { describe, expect, test } from "bun:test"
import { assertPersistenceBoundary } from "../src/persistence-boundary"

describe("Runtime persistence boundary", () => {
  test("accepts matching JDBC and PostgreSQL database identities", () => {
    expect(() => assertPersistenceBoundary({
      runtimeDatabaseUrl: "postgresql://nexum:secret@127.0.0.1:5432/nexum_craft",
      platformDatabaseUrl: "jdbc:postgresql://localhost:5432/nexum_craft",
    })).not.toThrow()
  })

  test("rejects a mismatch without exposing credentials", () => {
    expect(() => assertPersistenceBoundary({
      runtimeDatabaseUrl: "postgresql://nexum:runtime-secret@127.0.0.1:5432/nexum_runtime",
      platformDatabaseUrl: "jdbc:postgresql://127.0.0.1:5432/nexum_craft?sslmode=disable",
    })).toThrow("NEXUM_DATABASE_URL 与平台数据库不一致")

    try {
      assertPersistenceBoundary({
        runtimeDatabaseUrl: "postgresql://nexum:runtime-secret@127.0.0.1:5432/nexum_runtime",
        platformDatabaseUrl: "jdbc:postgresql://127.0.0.1:5432/nexum_craft?sslmode=disable",
      })
    } catch (error) {
      expect(String(error)).not.toContain("runtime-secret")
      expect(String(error)).not.toContain("jdbc:postgresql")
    }
  })
})
