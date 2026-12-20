# 全职法师 Star Tract Magic（Forge 1.20.1）

《全职法师》主题 Minecraft 模组，Forge 版。玩法目标：星尘碎片 → 魔力凝练 → 魔能积累 → 星子点亮考验 → 法师等级成长。

> 这是从 Fabric 版重做的 Forge 版工程。Fabric 版的源码不能直接搬（API 和映射名不同），但贴图、模型、语言文件已经搬过来了。

## 环境

| 项目 | 版本 |
| --- | --- |
| Minecraft | 1.20.1 |
| Forge | 1.20.1-47.2.20 |
| ForgeGradle | 6.0.x |
| Gradle | 8.1.1（wrapper 自带，不用另装） |
| JDK | 17（本机 `C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot`） |
| 映射 | official（Mojang 官方名） |

## 常用命令

首次同步会下载 Minecraft、Forge、映射和依赖，网络慢时需要 10～30 分钟，只慢这一次。

```powershell
# 1. 编译（第一次会做反编译与映射，最慢的一步）
.\gradlew build

# 2. 直接启动客户端调试（开发阶段用这个，不要每次打包 jar）
.\gradlew runClient

# 3. 打包成可发布的 jar，产物在 build/libs/
.\gradlew build
```

IDEA 里等价操作：右侧 Gradle 面板 → `Tasks` → `forgegradle runs` → `runClient` 双击运行。

## 目录说明

```
src/main/java/com/startractmagic/      Java 源码（包名 com.startractmagic）
  StarTractMagic.java                  主类，@Mod 注解 + 构造方法入口
src/main/resources/
  META-INF/mods.toml                   模组元数据（名字、版本、依赖）
  pack.mcmeta                          资源包描述
  logo.png                             模组列表图标
  assets/star_tract_magic/
    lang/zh_cn.json                    中文文本
    models/item/star_dust.json         物品模型
    textures/item/star_dust.png        物品贴图
gradle.properties                      版本号、mod_id、JDK 路径都在这
build.gradle                           构建脚本（一般不用动）
```

## 与 Fabric 版的对应关系

| Fabric | Forge |
| --- | --- |
| `ModInitializer.onInitialize()` | 主类构造方法 + `@Mod` |
| `Registry.register(...)` | `DeferredRegister` + 事件总线注册 |
| `fabric.mod.json` | `META-INF/mods.toml` |
| `Item` / `ItemStack`（Yarn 名） | 同名类，但方法名是官方名（如 `getItemInHand`、`isClientSide`） |
| `Text` | `Component` |
| `ServerPlayerEntity` | `ServerPlayer` |
| `ServerPlayNetworking` | `SimpleChannel` 自定义网络包 |
| `Screen`（Yarn 名） | `Screen`，但方法签名不同 |

## 下一步

1. 用 `DeferredRegister` 注册「星尘碎片」物品，接上已有的贴图与模型
2. 迁移魔力 / 魔能数据（Forge 用 `Capability` 或 `AttachmentType`，不再用 Fabric 的 NBT 接口）
3. 迁移星子考验 GUI（`Screen` + `SimpleChannel` 发包）
