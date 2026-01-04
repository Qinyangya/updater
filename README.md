# Updater

Updater 是一个用于管理 AppImage 应用的 Web 管理系统，提供应用创建、启动、停止、更新和日志查看等完整功能。项目采用前后端分离架构，使用 Kotlin 作为统一开发语言，后端基于 Vert.x 异步框架，前端采用 React 结合 Kotlin/JS，实现了高效的应用生命周期管理和集群同步更新能力。

## 项目概述

在现代 Linux 应用管理场景中，AppImage 格式因其便携性和独立性而广受欢迎。然而，管理大量 AppImage 应用的部署、更新和监控仍然是一个挑战。Updater 系统应运而生，它提供了一个集中的 Web 管理界面，让管理员能够轻松管理多个 AppImage 应用的整个生命周期。

系统的核心功能包括应用管理、应用更新、集群同步、日志查看和持久化存储。通过直观的 Web 界面，管理员可以创建新的应用配置，指定应用文件路径和启动参数，控制应用的启动和停止，监控应用运行状态，并实时查看应用的标准输出和错误日志。当应用需要更新时，系统支持通过 Web 界面上传新的应用文件，并可将更新操作同步到多个服务器节点，实现集群环境的统一部署。

架构层面，Updater 采用事件驱动的设计模式。所有应用状态变更都通过事件进行持久化，系统使用 NDJSON 格式存储事件流，支持状态重放和恢复。这种设计不仅保证了数据的完整性，还为未来添加审计、回滚等功能奠定了基础。

## 技术栈

### 后端技术栈

后端服务基于 Vert.x 5.0.5 框架构建，这是一个高性能的异步非阻塞 Web 框架，适合处理大量并发连接。使用 Kotlin 2.2.21 作为开发语言，充分发挥了静态类型安全和简洁语法的优势。HTTP 服务器采用 Vert.x Web，提供了路由管理、请求处理和静态文件服务能力。数据序列化使用 Jackson 库并集成了 Kotlin 模块，支持 Kotlin 数据类的自动序列化。日志系统采用 SLF4J Simple 实现，确保了良好的可观测性。构建工具使用 Gradle（Kotlin DSL），简化了依赖管理和构建配置。并发处理层面，系统充分利用了 Kotlin Coroutines，使异步代码编写更加简洁直观。

### 前端技术栈

前端应用采用 React 19.2.1 框架，通过 Kotlin/JS 2.2.21 编译为 JavaScript 执行，实现了前后端语言的统一。UI 组件库采用 Ant Design 6.1.1，提供了丰富且美观的组件，加速了开发进程。构建系统结合了 Kotlin/JS 编译器和 Bun 运行时，Bun 既作为开发时的 JavaScript 运行时，也作为生产环境的打包工具，显著提升了构建速度。图标库使用 @ant-design/icons，为界面提供了丰富的视觉元素。

## 快速开始

### 环境要求

在开始使用 Updater 之前，需要确保系统中已安装以下软件：

- **Java 运行环境**：需要 Java 17 或更高版本，用于运行后端 Kotlin/JVM 应用
- **Bun 运行时**：用于前端开发和构建，可从 [bun.sh](https://bun.sh) 获取安装包
- **Gradle**：项目包含 Gradle Wrapper，无需单独安装

### 安装步骤

1. 克隆项目仓库到本地机器
2. 进入项目目录，系统会看到两个主要子目录：`server/` 和 `browser/`
3. 首次运行时，系统会自动创建数据存储文件 `data.ndjson`，用于持久化应用配置和状态

### 启动开发环境

开发模式下，系统提供了一个便捷的启动命令，同时编译前端代码并启动后端服务器：

```bash
(cd browser/ && bun dev)
```

执行该命令后，Bun 会先编译 Kotlin/JS 代码到 `browser/public/dist/` 目录，然后启动后端服务器。服务器默认监听端口 44444，通过浏览器访问 `http://localhost:44444` 即可打开管理界面。

如果需要单独启动后端服务器（例如在前端已编译完成的情况下），可以执行：

```bash
cd server && ./gradlew run
```

### 生产部署

生产环境下，需要将前端代码编译并进行优化，然后打包后端为可执行 JAR 文件：

```bash
(cd browser/ && bun prod)
```

该命令会执行完整的生产构建流程：编译优化的 Kotlin/JavaScript 代码、打包前端资源、构建后端 JAR 文件。构建产物位于 `server/build/libs/` 目录，可直接使用 `java -jar` 命令运行。

## API 接口文档

后端服务提供 RESTful API 接口，所有接口默认使用 POST 请求方法，请求体为 JSON 格式（文件上传接口除外）。服务地址为 `http://localhost:44444`，API 密钥为 `8C9F82PB`（在生产环境中应通过配置文件修改）。

### 应用管理接口

#### 创建应用

`POST /api/app/create`

创建一个新的应用配置。应用配置包含应用的唯一标识符、名称、可执行文件路径、是否自动启动以及启动参数等信息。

**请求体**：
```json
{
  "id": "optional-uuid",
  "name": "应用名称",
  "filePath": "/path/to/app",
  "autoStart": true,
  "args": ["arg1", "arg2"]
}
```

参数说明：
- `id`：可选参数，应用唯一标识符，如不提供则自动生成 UUID
- `name`：应用名称，用于在管理界面显示
- `filePath`：AppImage 文件或可执行文件的绝对路径
- `autoStart`：是否在系统启动时自动启动该应用
- `args`：传递给应用的启动参数数组

**响应**：
```json
{
  "ok": true,
  "id": "uuid"
}
```

#### 更新应用配置

`POST /api/app/update`

更新已存在应用的配置信息。通过应用 ID 定位要更新的应用，可修改除 ID 外的所有配置项。

**请求体**：
```json
{
  "id": "uuid",
  "name": "新应用名称",
  "filePath": "/new/path",
  "autoStart": false,
  "args": ["new-args"]
}
```

**响应**：
```json
{
  "ok": true
}
```

#### 删除应用

`POST /api/app/remove`

删除指定的应用配置。删除操作会停止正在运行的应用进程，并移除相关的配置信息和持久化数据。

**请求体**：
```json
{
  "id": "uuid"
}
```

**响应**：
```json
{
  "ok": true
}
```

#### 获取应用列表

`POST /api/app/list`

获取系统中所有应用的配置和运行状态信息。支持通过 ID 参数查询单个应用的信息。

**请求体**：
```json
{
  "id": "optional-uuid"
}
```

**响应**：
```json
[
  {
    "id": "uuid",
    "name": "应用名称",
    "filePath": "/path/to/app",
    "autoStart": true,
    "args": ["arg1"],
    "pid": 12345
  }
]
```

响应字段说明：
- `pid`：应用进程 ID，如果应用未运行则为 null

### 应用控制接口

#### 启动应用

`POST /api/app/start`

启动指定的应用。系统会使用配置中的文件路径和启动参数创建新的进程。

**请求体**：
```json
{
  "id": "uuid"
}
```

**响应**：
```json
{
  "ok": true
}
```

#### 停止应用

`POST /api/app/stop`

停止正在运行的应用。系统会向应用进程发送终止信号，等待进程退出。

**请求体**：
```json
{
  "id": "uuid"
}
```

**响应**：
```json
{
  "ok": true
}
```

### 日志接口

#### 获取应用日志

`POST /api/app/logs`

获取应用的标准输出和错误输出日志。系统会实时捕获应用进程的输出流，并支持通过 API 查询。

**请求体**：
```json
{
  "id": "uuid"
}
```

**响应**：
```json
{
  "stdout": ["log line 1", "log line 2"],
  "stderr": ["error line 1"]
}
```

### 文件上传接口

#### 上传应用文件

`POST /api/app/upload`

上传新的应用文件到服务器，支持应用的在线更新。文件上传使用 `multipart/form-data` 格式，支持最大 2GB 的文件传输。

**请求参数**：
- Query 参数 `id`（必需）：应用唯一标识符
- Query 参数 `targetPath`（可选）：目标文件路径，默认使用应用配置中的 filePath
- Body：文件二进制数据

**响应**：
```json
{
  "ok": true
}
```

文件上传后，系统会自动更新应用配置中的文件路径，并可触发集群同步操作，将新文件分发到其他服务器节点。

## 项目结构

理解项目结构有助于开发者快速定位代码和进行功能扩展。项目采用标准的 Gradle 多模块结构，每个模块负责特定的功能领域。

```
Updater/
├── browser/                 # 前端 React 应用
│   ├── src/
│   │   └── jsMain/kotlin/  # Kotlin/JS 源码
│   │       ├── Main.kt     # 主 React 组件
│   │       ├── Helpers.kt  # API 调用等辅助函数
│   │       ├── AntdWrappers.kt  # Ant Design 组件封装
│   │       └── AntdIcons.kt     # 图标导入
│   ├── public/
│   │   ├── index.html      # HTML 入口文件
│   │   └── dist/           # 构建输出目录
│   ├── build.gradle.kts    # Kotlin/JS 构建配置
│   └── package.json        # Bun 包管理配置
├── server/                 # 后端 Vert.x 服务
│   ├── src/
│   │   └── main/kotlin/
│   │       └── cyou/kw92/updater/
│   │           ├── Main.kt              # 应用入口点
│   │           ├── MainVerticle.kt     # Web 服务器和路由定义
│   │           ├── AppConfig.kt         # 应用配置数据类
│   │           ├── State.kt            # 状态管理和持久化
│   │           └── Event.kt            # 事件类型定义
│   ├── build.gradle.kts    # Kotlin/JVM 构建配置
│   ├── data.ndjson         # 应用状态持久化文件
│   └── public -> ../browser/public  # 静态文件软链接
├── README.md               # 项目文档
├── GEMINI.md               # AI 辅助开发说明
└── CLAUDE.md -> GEMINI.md  # 符号链接
```

### 核心模块说明

**Main.kt**（后端入口）：应用的启动点，负责创建 Vert.x 实例并部署主 Verticle。它是整个后端服务的引导类。

**MainVerticle.kt**（Web 服务器）：定义了 HTTP 服务器和所有 API 路由，处理静态文件服务和请求分发。该类采用 Vert.x 的 Verticle 模式，实现了模块化和可扩展性。

**State.kt**（状态管理）：采用单例模式管理应用状态，使用事件溯源模式持久化所有状态变更。该模块是系统的核心，负责维护应用列表和进程管理。

**Event.kt**（事件系统）：定义了各种事件类型，如 AppCreated（应用创建）、AppStarted（应用启动）、Stdout（标准输出）等。事件是状态变更的唯一来源。

**AppConfig.kt**（配置模型）：定义了应用配置的数据结构，包含所有配置字段的 Kotlin 数据类。

**Main.kt**（前端入口）：React 应用的主组件，负责渲染整个管理界面和处理用户交互。

**Helpers.kt**（辅助工具）：提供 API 调用、数据转换等辅助函数，简化前端代码编写。

## 开发指南

### 编译命令

在修改代码后，只需要编译而不执行程序，可使用以下命令：

**服务器端编译**：
```bash
(cd server/ && ./gradlew classes)
```

该命令会编译 Kotlin/JVM 代码到 `build/classes/kotlin/main/` 目录，用于快速检查语法错误。

**浏览器端编译**：
```bash
(cd browser/ && ./gradlew compileProductionExecutableKotlinJs)
```

该命令会编译 Kotlin/JS 代码到 `build/compileSync/main/productionExecutable/kotlin/` 目录，生成优化的 JavaScript 文件。

### 集群配置

系统支持将应用更新操作同步到多个服务器节点，实现集群环境的统一部署。集群配置需要在应用配置中指定所有服务器的地址和认证信息。当执行文件上传操作时，系统会自动将文件分发到所有配置的节点，并在每个节点上执行相同的更新操作。

### 数据持久化

系统使用 NDJSON（换行分隔的 JSON）格式存储所有事件，每行代表一个事件对象。这种格式便于追加和流式处理。数据文件位于 `server/data.ndjson`，系统启动时会重放所有事件以恢复应用状态。这种设计使得数据备份和迁移变得简单，只需复制数据文件即可。

### 静态文件服务

后端服务器配置了静态文件服务，将 `browser/public/` 目录映射到 HTTP 服务器的根路径。所有静态资源禁用了缓存，确保开发时修改能够立即生效。生产环境建议启用缓存以提升性能。

## 注意事项

- **文件上传目录**：默认使用 `file-uploads` 目录存储上传的文件，确保该目录有足够的磁盘空间
- **静态文件目录**：`public/` 目录通过 `/*` 路径访问，用于提供前端资源
- **API 密钥**：生产环境中请修改默认 API 密钥，可通过配置文件或环境变量设置
- **进程权限**：确保运行服务器的用户有权限执行目标应用文件
- **端口占用**：默认端口 44444，如需修改请在配置文件中调整
- **自动启动**：配置了自动启动的应用会在服务器启动时自动运行，需谨慎使用
- **日志管理**：系统不会自动清理日志文件，长时间运行可能产生大量日志数据，建议定期清理
- **文件大小限制**：单次上传文件限制为 2GB，大文件上传建议分块进行
