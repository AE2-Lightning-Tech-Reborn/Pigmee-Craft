# 猪咪合成站与 IPN 划动操作回归

## 验证范围

AE2 的 `RepoSlot` 是客户端虚拟条目，其 `Slot.index` 与服务端菜单槽号可能重合。
IPN 划动回调会记录原始 Slot，并将槽号交给 `ContainerClicker.shiftClick` 或 `qClick`。
`IpnContainerClickerMixin` 在猪咪合成站界面中识别原始 `RepoSlot`，取消这些额外操作。
正常 AE2 Shift 提取、真实背包格子的 IPN 操作继续使用各自的原有入口。

本分支使用 Java 17、Minecraft 1.20.1 和 Forge。固定组合为 IPN 1.10.20、libIPN 4.0.2、KotlinForForge 4.12.0，均由测试脚本按需加载。

## 运行

启动脚本会在 `build/ipn-client-validation/<模式>/client` 创建独立测试世界，探针会清空测试玩家背包并改写测试区域。

```sh
./gradlew -I scripts/pigmee-ipn-client.init.gradle runClient \
  -PpigmeeWithAe2=true -PpigmeeIpnMode=fixed \
  -PlightningTechJar=/absolute/path/to/ae2lt-forge-1.20.1-2.1.4.jar \
  -PthunderboltJar=/absolute/path/to/thunderbolt-forge-1.20.1-2.0.5.jar
```

改为 `-PpigmeeIpnMode=absent` 可验证未安装 IPN 时的启动、合成站界面和正常提取。

结果写入对应游戏目录的 `pigmee-ipn-fixed.txt` 或 `pigmee-ipn-absent.txt`。
探针完成后客户端退出，Gradle 会检查本次新生成的结果文件。

## 检查项目

- IPN 真实划动回调作用于铁锭虚拟条目时，快捷栏中的 7 个钻石保持不变。
- 正常 AE2 Shift 点击提取 64 个铁锭，钻石保持不变。
- 开启划动合成输出格选项后，重复 Shift 和 Ctrl+Q 虚拟条目操作保持物品数量。
- 对真实快捷栏格使用 IPN 划动，7 个钻石存入相邻箱子。
- `absent` 模式验证 IPN 缺席时的界面和提取行为。

探针调用 IPN 1.10.20 的 Kotlin 划动回调对象和 AE2 屏幕分派方法，并检查实际客户端/集成服务端的数据包结果。源码位于 `src/jdb/java`，生产发布包排除该源集。
