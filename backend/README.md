# Nexum Craft Backend

Spring Boot 业务后端，负责私有化平台的认证、组织、权限、项目和工作区业务边界。nexum-ai Agent Runtime 由独立服务承载，后续通过 Bridge 接入。

## 本地运行

后端默认使用 `dev` profile，启动前需要提供 PostgreSQL 连接信息和平台标识：

```bash
export SPRING_PROFILES_ACTIVE=dev
export SPRING_DATASOURCE_URL='jdbc:postgresql://localhost:5432/nexum_craft'
export SPRING_DATASOURCE_USERNAME='nexum_craft'
export SPRING_DATASOURCE_PASSWORD='CHANGE_ME'
export NEXUM_PLATFORM_ID='company-demo'
mvn spring-boot:run
```

## 测试与构建

```bash
mvn test
mvn package
```

测试使用独立 H2 内存数据库和 `test` profile，不连接开发或生产数据库。生产 profile 要求通过部署环境注入数据库连接、连接池上限和平台标识。
