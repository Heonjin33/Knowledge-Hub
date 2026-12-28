# 《知学·师生智能学习平台》前端项目

## 技术栈
- Vue 3 + TypeScript
- Vite 6.x
- Ant Design Vue 4.x
- Pinia 2.x (状态管理)
- Vue Router 4.x
- Axios 1.x

## 开发
```bash
# 安装依赖
npm install

# 启动开发服务器
npm run dev

# 构建生产版本
npm run build
```

## 界面主题
采用浅色界面和靛蓝强调色，使用本机中文字体。共享色彩、字号和间距在 `src/assets/styles/global.css` 中维护，Ant Design Vue 主题在 `src/App.vue` 中配置。

## API 基础地址
- 开发环境：`http://localhost:8123/api`
- 后端接口使用 Session + Redis 维持登录状态

## 主要页面

- `/login`：登录页
- `/register`：注册页
- `/forgot-password`：找回密码
- `/`：首页工作台
- `/ai-assistant`：AI 助教
- `/classroom`：我的班级
- `/classroom/:classId`：班级空间，包含公告、共享文件、成员头像墙和班级日历
- `/admin/rag`：RAG 知识库管理，仅管理员可见
- `/profile`：个人资料

## 班级空间前端说明

- `src/api/classspace.ts` 封装班级空间接口。
- `src/types/classspace.ts` 定义公告、共享文件、日历事件等类型。
- `src/views/classroom/detail.vue` 实现班级空间页面。
- 图片和 PDF 文件支持预览，其他格式点击预览时提示“暂不支持预览，请下载”。
- 退出登录使用 `window.location.replace('/login')`，确保退出后立即回到登录页。
