# 开发

(cd browser/ && bun dev)

# 打包

(cp -R browser/public server/build/libs/)

# 行为

- AI 修改完代码之后只编译不执行
  - 服务器端: (./gradlew classes)
  - 浏览器端: (./gradlew compileProductionExecutableKotlinJs)
