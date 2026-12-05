<div align="center">

# 🌿 本地乡村旅游分时预约与智能导览平台

**Rural Tourism Mini Program & Management Platform**

[![Java](https://img.shields.io/badge/Java-8-orange.svg)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-2.7.18-6DB33F.svg)](https://spring.io/projects/spring-boot)
[![Vue 3](https://img.shields.io/badge/Vue-3.5-4FC08D.svg)](https://vuejs.org/)
[![Element Plus](https://img.shields.io/badge/Element%20Plus-2.8-409EFF.svg)](https://element-plus.org/)
[![MySQL](https://img.shields.io/badge/MySQL-8.0-4479A1.svg)](https://www.mysql.com/)
[![WeChat MiniProgram](https://img.shields.io/badge/WeChat-MiniProgram-07C160.svg)](https://developers.weixin.qq.com/miniprogram/dev/framework/)
[![Docker Compose](https://img.shields.io/badge/Docker-Compose-2496ED.svg)](https://docs.docker.com/compose/)

一款面向本地乡村文旅场景的**全栈前后端分离项目**（微信小程序游客端 + Vue 3 运营中台 + Spring Boot 服务端 + 自动化测试与并发压测体系）。  
聚焦解决本地乡村采摘园、农家乐、露营地及生态观光区**“缺线上分时限流、节假日易超卖、现场核销效率低、缺乏客流数据统计”**等核心痛点。

[核心亮点](#-核心技术与业务亮点) • [系统架构](#-系统架构) • [界面预览](#-系统界面展示) • [并发压测与QA](#-质量保障与高并发防超卖验证) • [一键部署](#-docker-compose-一键部署上线)

</div>

---

## ✨ 核心技术与业务亮点

区别于普通的增删改查（CRUD）演示系统，本项目重点落地了 **5 项工程化与算法亮点**：

1. **🧠 个性化混合推荐算法（Item-CF + 类目偏好 + 冷启动降级）**
   - 后端 [RecommendationService.java](backend/src/main/java/com/rural/tourism/service/RecommendationService.java) 基于游客的预约、收藏、评分构建交互矩阵，利用**余弦相似度**计算物品协同过滤得分，融合用户历史类目偏好权重，并针对新游客冷启动自动切换至“口碑 + 热度加权”推荐，小程序首页实时展示「猜你喜欢」及动态推荐理由。
2. **⚡ 高并发分时预约“防超卖”与原子回滚机制**
   - 预约下单采用 MySQL InnoDB 事务 + 条件原子更新（`WHERE id = ? AND status = 1 AND remain_count >= ?`），彻底杜绝并发抢单导致的负库存超卖；
   - 取消预约采用原子状态流转（`WHERE id = ? AND status = 0`）+ 越权校验（防 IDOR），仅状态流转成功时才回滚名额，避免重复点击导致库存虚增；配合定时任务每日自动关闭过期未核销订单。
3. **📍 微信原生地图导览 + Haversine 球面距离排序**
   - 服务端 [GeoUtil.java](backend/src/main/java/com/rural/tourism/common/GeoUtil.java) 实现标准 Haversine 公式计算景点距游客精确公里数；小程序集成原生 `<map>` 景点标点气泡与 `wx.openLocation` 一键调起导航。
4. **🎫 Canvas 真实电子二维码门票 & 生产级运营工具**
   - 小程序端通过零依赖 QR Code Version 1-L 矩阵算法在 `<canvas type="2d">` 实时绘制**手机可扫描识别的电子核销二维码**；
   - 管理后台集成 **ECharts 三图联动大屏**（7日趋势折线 + 热门 Top 5 柱状 + 订单状态分布环形图）、**本地图片真实上传**与 **UTF-8 BOM Excel 报表一键导出**。
5. **🧪 企业级接口自动化回归 & 100 并发压测报告**
   - 内置零依赖自动化测试套件 [tests/run_full_test.mjs](tests/run_full_test.mjs)，覆盖 **401 未鉴权、403 越权防护、参数边界校验、跨用户取消拦截、100 并发抢 10 名额零超卖验证**，并自动输出可视化 HTML 质量报告。

---

## 🏗 系统架构

```mermaid
flowchart TB
    subgraph Client["多端访问层"]
        MP["微信小程序游客端<br/>(WXML / WXSS / JS / Canvas QR / Map)"]
        Admin["Vue 3 运营管理后台<br/>(Element Plus / ECharts / Axios)"]
    end

    subgraph Gateway["Nginx 反向代理（Docker 生产环境）"]
        NG["Nginx 1.27<br/>SPA 托管 + /api /static /uploads 代理"]
    end

    subgraph Server["Spring Boot 2.7 核心业务层"]
        Auth["JWT 认证 & 角色权限拦截器"]
        Rec["Item-CF 混合推荐服务"]
        Geo["Haversine 距离导览服务"]
        Book["分时预约 / 防超卖 / 核销 / 定时过期"]
        Dash["ECharts 看板聚合 / 文件上传 / CSV导出"]
    end

    subgraph Storage["持久化存储层"]
        MySQL[("MySQL 8.0 (InnoDB 事务锁)")]
        Uploads["本地/持久化上传图片卷"]
    end

    MP --> NG
    Admin --> NG
    NG --> Auth
    Auth --> Rec & Geo & Book & Dash
    Rec & Geo & Book & Dash --> MySQL
    Dash --> Uploads
```

---

## 📸 系统界面展示

> 💡 将你的实机运行截图放入 `docs/screenshots/` 目录后，下方画廊会在 GitHub 主页自动渲染：

| 微信小程序首页与「猜你喜欢」 | 乡村地图导览与距离排序 | 预约详情与 Canvas 二维码门票 |
| :---: | :---: | :---: |
| ![小程序首页](docs/screenshots/mp-home.png) | ![地图导览](docs/screenshots/mp-map.png) | ![电子二维码门票](docs/screenshots/mp-ticket.png) |

| Vue 3 运营数据看板（ECharts） | 预约订单与核销码一键核销 | 自动化测试与并发压测 HTML 报告 |
| :---: | :---: | :---: |
| ![数据看板](docs/screenshots/admin-dashboard.png) | ![订单核销](docs/screenshots/admin-bookings.png) | ![测试报告](docs/screenshots/qa-report.png) |

---

## 🧪 质量保障与高并发防超卖验证

在后端运行状态下执行自动化测试脚本：
```bash
node tests/run_full_test.mjs
```
脚本将自动执行 **16 条接口自动化断言 + 100 并发抢 10 个名额压力测试**，并自动生成 `docs/测试与压测可视化报告.html`。

### 测试覆盖矩阵（节选）
| 维度 | 典型验证项 | 预期与实测结果 |
| :--- | :--- | :--- |
| **安全与越权** | 未登录访问预约列表 / 普通游客访问管理后台 / 游客 B 越权取消游客 A 订单 | 精准返回 `401` / `403` / `403` |
| **边界值校验** | 预约人数 `0` 人、`11` 人、非法手机号格式、上传非图片后缀 | 参数校验拦截返回 `400` |
| **事务与状态机** | 下单扣减 → 取消精准回滚名额 → 重复取消拦截 / 核销流转 | 名额与订单状态强一致 |
| **100 并发防超卖** | 100 并发请求同时抢夺同一时段最后 10 个名额 | **精确成功 10 单、优雅拦截 90 单、0 报错、最终剩余 0（零超卖）** |

> 📌 详细黑盒测试用例文档见：[docs/系统测试用例与压测报告.md](docs/系统测试用例与压测报告.md)

---

## 🚀 Docker Compose 一键部署上线

适合在学生云服务器（2核2G Ubuntu/CentOS）快速公网部署，完整图文步骤见 [docs/云服务器一键部署指南.md](docs/云服务器一键部署指南.md)：

```bash
# 1. 复制环境变量配置（修改其中的数据库密码与 JWT 密钥）
cp .env.example .env

# 2. 一键构建并后台启动 MySQL 8.0 + Spring Boot + Vue 3 / Nginx
docker compose up -d --build

# 3. 查看运行状态
docker compose ps
```
启动成功后，浏览器直接访问 `http://<服务器IP>` 即可体验管理后台（默认演示账号：`admin` / `123456`）。

---

## 💻 本地开发环境快速启动

1. **数据库初始化**：将 [sql/init.sql](sql/init.sql) 导入本地 MySQL 8.0（若此前已导入旧版表结构，请按需运行 [sql/upgrade_v2.sql](sql/upgrade_v2.sql) 与 [sql/upgrade_v3.sql](sql/upgrade_v3.sql) 补齐经纬度与 `sys_audit_log` 审计日志表）。
2. **启动后端**：使用 IntelliJ IDEA 打开 `backend/` 目录（JDK 8），新建或确认 `src/main/resources/application-local.yml` 中的本地数据库密码后运行 `RuralTourismApplication`（端口 `8080`；本地无 Redis 时缓存会自动降级为内存模式）。
   - 在线接口文档（Knife4j OpenAPI 3）：启动后端后访问 `http://127.0.0.1:8080/doc.html`
   - 后端单元测试：在 `backend/` 目录下运行 `mvn test`
3. **启动管理后台**：
   ```bash
   cd admin-web
   npm install
   npm run dev
   ```
   浏览器访问 `http://localhost:5173`。
4. **运行微信小程序**：使用 **微信开发者工具** 导入 `miniprogram/` 目录（测试号模式，勾选「不校验合法域名」即可直连 `127.0.0.1:8080`）。

---

## 📂 项目目录结构

```text
rural-tourism-platform/
├── backend/                    # Spring Boot 2.7 + MyBatis-Plus + JWT 后端服务
│   ├── Dockerfile              # 多阶段容器构建（含阿里云 Maven 加速）
│   └── src/main/java/com/rural/tourism/
├── admin-web/                  # Vue 3 + Element Plus + ECharts 管理后台
│   ├── Dockerfile              # 多阶段构建 + Nginx 反向代理
│   └── nginx.conf
├── miniprogram/                # 微信小程序游客端（原生开发，含地图与 Canvas 二维码）
├── sql/                        # MySQL 8.0 初始化脚本与增量升级脚本
├── tests/                      # 零依赖接口自动化回归与 100 并发防超卖压测脚本
├── docs/                       # 开题报告、数据库接口文档、测试用例与云部署指南
├── docker-compose.yml          # MySQL + 后端 + 前端/Nginx 一键编排
└── .env.example                # 部署环境变量安全模板
```
