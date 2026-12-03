UPDATE model_configurations
SET provider = CASE provider
    WHEN '公司统一模型网关' THEN 'COMPANY_GATEWAY'
    WHEN 'company-gateway' THEN 'COMPANY_GATEWAY'
    WHEN '私有化推理节点' THEN 'PRIVATE_INFERENCE_NODE'
    WHEN 'private-inference-node' THEN 'PRIVATE_INFERENCE_NODE'
    WHEN '本地模型服务' THEN 'LOCAL_MODEL_SERVICE'
    WHEN 'local-model-service' THEN 'LOCAL_MODEL_SERVICE'
    WHEN 'OpenAI 兼容网关' THEN 'OPENAI_COMPATIBLE_GATEWAY'
    WHEN 'openai-compatible-gateway' THEN 'OPENAI_COMPATIBLE_GATEWAY'
    ELSE provider
END;

UPDATE model_configurations
SET capabilities_json = replace(capabilities_json, '"文本输入"', '"text-input"');
UPDATE model_configurations
SET capabilities_json = replace(capabilities_json, '"代码生成"', '"code-generation"');
UPDATE model_configurations
SET capabilities_json = replace(capabilities_json, '"代码补全"', '"code-completion"');
UPDATE model_configurations
SET capabilities_json = replace(capabilities_json, '"代码分析"', '"code-analysis"');
UPDATE model_configurations
SET capabilities_json = replace(capabilities_json, '"复杂推理"', '"reasoning"');
UPDATE model_configurations
SET capabilities_json = replace(capabilities_json, '"推理"', '"reasoning"');
UPDATE model_configurations
SET capabilities_json = replace(capabilities_json, '"长上下文"', '"long-context"');
UPDATE model_configurations
SET capabilities_json = replace(capabilities_json, '"图片输入"', '"image-input"');
UPDATE model_configurations
SET capabilities_json = replace(capabilities_json, '"图片理解"', '"image-understanding"');
UPDATE model_configurations
SET capabilities_json = replace(capabilities_json, '"工具调用"', '"tool-calling"');
UPDATE model_configurations
SET capabilities_json = replace(capabilities_json, '"函数调用"', '"function-calling"');
UPDATE model_configurations
SET capabilities_json = replace(capabilities_json, '"流式输出"', '"streaming"');

ALTER TABLE model_configurations
    ADD CONSTRAINT ck_model_configurations_provider
    CHECK (provider IN (
        'COMPANY_GATEWAY',
        'PRIVATE_INFERENCE_NODE',
        'LOCAL_MODEL_SERVICE',
        'OPENAI_COMPATIBLE_GATEWAY'
    ));
