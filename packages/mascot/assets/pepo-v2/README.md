# Kumepo / Pepo 吉祥物 V2.0

保留 V1 的 8 个独立 SVG，扩展 12 个动作与角度，共 20 个静态角色。原始冬眠熊轮廓与四个核心品牌色未修改。新增道具使用柔和的辅助色。

- `static/`：透明背景，统一 viewBox 0 0 1536 1536。
- `animated/`：7 个 CSS 动画 SVG，支持 prefers-reduced-motion，静止时有完整角色。
- `icons/`：4 个满版方形图标 SVG、PNG 导出，珊瑚橘主图标有 1024/512/192/64/32px，附单色轮廓。
- `legacy/`：原始八款及说明，完整保留。
- `index.html`：解压后在浏览器打开，预览静态角色、动画与图标。
- `manifest.json`：状态映射与调色板。

## 前端使用

```html
<img src="/pepo/static/01-sleep.svg" alt="" width="120" height="120">
<img src="/pepo/animated/breathing.svg" alt="" width="120" height="120">
```

状态示例：idle=01-sleep；recording=04-listen；running=05-focus 或 12-keyboard；success=06-done；error=07-oops；offline=16-rain；queued=17-waiting；thinking=18-thinking。

设计约束：保持奶油白主轮廓、低位置偏左的五官、双耳与小鼻子。不拉伸画布比例。主轮廓在白色背景对比度有限，建议放在有色容器内。所有 SVG 由路径和基本形状组成，没有嵌入图片或外部依赖。

动画主要面向现代浏览器及 WebView；Android/iOS 原生 SVG 加载器不一定支持 CSS 动画，可使用 manifest 中的静态回退，或自行接入原生动画。未在真实设备或应用商店上架流程中测试。侧面与背面为二维概念稿，并非精确三维转面。图标未生成平台工程配置（Android adaptive icon / iOS asset catalog）。
