# 远程工作站开发与验证

环境：Minecraft 1.21.1、NeoForge 21.1.220、Java 21。开发分支：`dev/pigmee-workstation-hardening-20261208`。

## 第一阶段：原生事件与会话撤销

右键方块的全部 NeoForge 监听器返回后，再检查当前租约、身份和停驻请求。取消事件返回 `PASS` 或 `useItem=FALSE` 时，禁止继续执行空中物品使用。原生动作中的停驻请求在动作返回后结算，避免保存仍会变化的库存；失效动作返回时清除移动、持续使用和容器。

2026-12-08 独立存档验证：

| 测试组 | 必需用例 | 结果 |
| --- | ---: | --- |
| 原有原生动作基线 `pigmeecraft_pigmee_actions` | 1 | 通过 |
| 新增事件兼容 `pigmeecraft_pigmee_compat` | 4 | 全部通过 |

新增用例覆盖：取消且返回 PASS 不进食、禁止物品使用不进食、hook 内撤销租约不放置/扣料、hook 内停驻后恢复库存完整。使用原生服务端世界、玩家身体、事件总线和存档流程。

## 运行方法

使用 Java 21 和仓库 wrapper。未发布的开发依赖可用 `-PlightningTechJar=<对应 NeoForge jar>`、`-PthunderboltJar=<对应 NeoForge jar>` 指定本地构建。每组测试使用新的存档目录：

```powershell
./gradlew.bat --no-daemon --max-workers=2 -I scripts/pigmee-p0-test.init.gradle `
  -PlightningTechJar=<jar> -PthunderboltJar=<jar> `
  -PpigmeeTestNamespace=pigmeecraft_pigmee_compat `
  -PpigmeeGameTestDirectory=<新目录> runGameTestServer
```

Gradle 入口同时检查本次日志的非空必需测试通过记录。新增命名空间使用自己的最小结构模板。开发日志保存在忽略的 `build/` 目录；过程提交仅保留本地。
