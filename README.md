# 资源管理器（Resource Manager）

一个面向 Android 的本地资源管理器：把照片和随手写的文字收进同一个地方，再以**图片集、小说、漫画**的形式重新阅读。项目使用 Kotlin + Jetpack Compose 编写，无数据库、无网络依赖，所有数据保存在应用私有目录。

## 功能特性

- **资源管理**：拍摄或导入图片、导入/新建文本；支持搜索、筛选、重命名、收藏、删除。
- **图片来源选择**：导入图片时可选择“图库 / 相册”“文件管理器”或“拍照”，图库来源通过系统应用选择器打开，可直接使用手机自带相册。
- **图片集**：自定义图片集，批量加入/移除图片，幻灯片播放。
- **小说**：写随手记、导入文本；自动按“第X章 / Chapter N”分章；宋体排版、首行缩进、字号调节、纸色/纯白/夜间主题、章节跳转与翻页。点击小说会先进入作品首页，看封面、简介和字数、章节信息，点“开始阅读”才进入正文。
- **正文内嵌插图**：编辑时把光标放到任意位置再插入图片，阅读时插图按正文顺序就地显示，点击可放大。
- **漫画**：拍摄或导入照片作为分镜，调整顺序，编辑页支持一键倒序（再点一次恢复），支持纵向连续下滑 / 横向整页翻页（自动吸附，下一页在右侧），纵向阅读可切换「无框版」让上下图片完全贴合、没有缝隙和边框，以及原图 / 黑白 / 高对比效果；阅读页可一键把整篇漫画旋转 90° 横过来看，再点一次恢复竖屏。可自行设定每章页数，底部中间的章节入口能直接跳到任意一章；停在章节最后一页时“下一格”会变成“下一章”。点击分镜进入漫画专属的纯净查看器，只有图片，没有收藏、分享、删除等按钮，支持双指缩放、双击放大、左右滑动翻页。点击漫画会先进入作品首页（封面、简介、格数与章节信息），点“开始观看”才进入阅读；右上角按钮进入编辑。
- **导入模式**：设置中可选图片默认导入方式：
  - 复制模式：复制到应用私有空间，原图删除也不受影响；
  - 引用模式：只记录 URI，不占额外空间；来源不支持持久授权时自动回退为复制。
  - 漫画分镜与小说插图始终使用复制模式，保证后台清理后依然可用。
- **拍照直存**：相机拍出的照片直接移动/保存到资源库媒体目录，并在拍摄后打开查看器确认。

## 技术栈

| 项目 | 说明 |
| --- | --- |
| 语言 | Kotlin 2.2 |
| UI | Jetpack Compose + Material 3 |
| 构建 | Android Gradle Plugin 9.4 / Gradle Wrapper |
| 兼容范围 | minSdk 26，targetSdk 37 |
| 存储 | 应用私有目录 JSON 索引 + SharedPreferences |
| 图片 | BitmapFactory 采样解码 + EXIF 旋转 + Compose ColorMatrix 滤镜 |
| 相机 | FileProvider + `ACTION_IMAGE_CAPTURE` |
| 权限 | `READ_MEDIA_IMAGES`（Android 13+）/ `READ_EXTERNAL_STORAGE`（maxSdkVersion 32） |

项目没有引入 Room、网络框架或图片加载库，便于离线构建与阅读源码。

## 目录结构

```text
.
├── app/
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/first/fileexplorer/
│       │   ├── MainActivity.kt
│       │   ├── data/
│       │   │   ├── LibraryRepository.kt   # 资源、图片集、漫画、插图索引与持久化
│       │   │   └── SettingsRepository.kt  # 导入模式偏好
│       │   ├── ui/
│       │   │   ├── App.kt                 # 页面栈、来源选择弹窗、权限与拍照
│       │   │   ├── components/            # 通用组件（图片、旋转适配、作品首页、对话框、系统栏）
│       │   │   ├── screens/               # 首页/资源/图集/功能/小说/漫画/阅读器等
│       │   │   └── theme/
│       │   └── util/
│       │       ├── ComicChapters.kt       # 按每章页数切分漫画章节
│       │       ├── ImageUtils.kt          # 图片解码、旋转、漫画滤镜
│       │       └── NovelParser.kt         # 章节与正文块解析
│       └── res/xml/file_paths.xml         # FileProvider 配置
├── gradle/
│   └── libs.versions.toml
├── gradlew / gradlew.bat
├── build.gradle.kts
├── settings.gradle.kts
└── README.md
```

## 构建与运行

### Android Studio

用 Android Studio 打开项目根目录，同步 Gradle 后运行 `app` 模块即可。需要 Android SDK Platform 37。

### 命令行

```bash
./gradlew :app:assembleDebug
```

生成的 APK 位于：

```text
app/build/outputs/apk/debug/app-debug.apk
```

## 数据存放说明

所有数据都在应用自己的私有目录里，不会扫描公共相册：

```text
filesDir/
├── library.json        # 所有资源、图片集、漫画、插图的索引
├── media/              # 复制模式图片、文本、拍照照片
└── camera/             # 相机临时输出（导入后清理）
```

设置偏好保存在 `SharedPreferences` 的 `settings.xml` 中。

卸载应用或清除应用数据会删除以上全部内容。

## 正文插图格式

编辑器在光标处插入图片时，会在正文中写入一行标记：

```text
[[img:<资源ID>]]
```

`NovelParser` 会把正文拆成文字块与图片块，阅读器按出现顺序渲染。该标记不会计入字数统计。

## 已知限制

- 暂无云同步和多设备支持。
- 引用模式依赖相册原图存在且有读取权限；漫画和小说内已强制改为复制模式。
- 引用模式无法长期持有权限的来源会自动回退为复制。
- 图片缩略图按最大边采样解码，超长小说正文为单页滚动而非真实分页排版。


## License

[MIT](LICENSE)
