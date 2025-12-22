# 开发

(cd browser/ && bun dev)

# 打包

(cd browser/ && bun prod)

# 行为

- AI 修改完代码之后只编译不执行
  - 服务器端: (cd server/ && ./gradlew classes)
  - 浏览器端: (cd browser/ && ./gradlew compileProductionExecutableKotlinJs)
