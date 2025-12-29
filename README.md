# Updater API 接口文档

**服务地址**: `http://localhost:44444`

所有接口均为 POST 请求，请求体为 JSON 格式（除 upload 外）。

## 接口列表

| 接口 | 说明 |
|------|------|
| `POST /api/app/create` | 创建应用 |
| `POST /api/app/update` | 更新应用配置 |
| `POST /api/app/remove` | 删除应用 |
| `POST /api/app/start` | 启动应用 |
| `POST /api/app/stop` | 停止应用 |
| `POST /api/app/list` | 获取应用列表 |
| `POST /api/app/logs` | 获取应用日志 |
| `POST /api/app/upload` | 上传应用文件 |

---

## 接口详情

### POST /api/app/create
创建应用配置

**请求**:
```json
{
  "id": "optional-uuid",
  "name": "应用名称",
  "filePath": "/path/to/app",
  "autoStart": true,
  "args": ["arg1", "arg2"]
}
```

**响应**:
```json
{
  "ok": true,
  "id": "uuid"
}
```

---

### POST /api/app/update
更新应用配置

**请求**:
```json
{
  "id": "uuid",
  "name": "新应用名称",
  "filePath": "/new/path",
  "autoStart": false,
  "args": ["new-args"]
}
```

**响应**:
```json
{
  "ok": true
}
```

---

### POST /api/app/remove
删除应用

**请求**:
```json
{
  "id": "uuid"
}
```

**响应**:
```json
{
  "ok": true
}
```

---

### POST /api/app/start
启动应用

**请求**:
```json
{
  "id": "uuid"
}
```

**响应**:
```json
{
  "ok": true
}
```

---

### POST /api/app/stop
停止应用

**请求**:
```json
{
  "id": "uuid"
}
```

**响应**:
```json
{
  "ok": true
}
```

---

### POST /api/app/list
获取应用列表

**请求**:
```json
{
  "id": "optional-uuid"
}
```

**响应**:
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

---

### POST /api/app/logs
获取应用日志

**请求**:
```json
{
  "id": "uuid"
}
```

**响应**:
```json
{
  "stdout": ["log line 1", "log line 2"],
  "stderr": ["error line 1"]
}
```

---

### POST /api/app/upload
上传应用文件

**请求**: `multipart/form-data`
- Query 参数: `id` (必需), `targetPath` (可选，默认使用配置的 filePath)
- Body: 文件

**响应**:
```json
{
  "ok": true
}
```

---

## 注意事项

- 文件上传目录: `file-uploads`
- 静态文件目录: `public/`（通过 `/*` 路径访问）
- 静态服务已禁用缓存
- id 为 UUID 格式字符串
