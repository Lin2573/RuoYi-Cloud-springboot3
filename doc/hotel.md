# 酒店管理系统改造说明

> 本轮改造范围：数据库 + 后端接口。前端 Vue 页面尚未生成（菜单已建好，点开暂为空白），详见文末「待办」。

## 1. 代码结构

业务代码全部放在 `ruoyi-system` 模块内，包路径 `com.ruoyi.system.hotel`：

```
com.ruoyi.system.hotel
├── config/       HotelPayProperties（支付配置）、HotelMyBatisConfig（下划线转驼峰）
├── controller/   9 个 Controller（房型/房间/房价/房价策略/订单/住客/入住/支付/报表）
├── domain/       9 个实体 + form/ 4 个请求体 + vo/ 3 个视图对象
├── mapper/       9 个 Mapper 接口
├── service/      8 个 Service（房型/房间/房价/订单/住客/入住/支付/报表）
└── util/         HotelUtils（日期/单号）、AlipaySignUtils（RSA2 签名验签）
```

资源文件：`src/main/resources/mapper/hotel/*.xml`（9 个 Mapper XML）。

没有新增微服务，因此**不需要**改 Nacos、不需要加网关路由：现有 `/system/**` 路由会自动把
`http://网关:8080/system/hotel/**` 转发到 `ruoyi-system` 的 `/hotel/**`。

## 2. 数据库

脚本：`sql/hotel_20261118.sql`（已在 `ry-cloud` 库执行）。

### 2.1 业务表

| 表名 | 说明 |
| --- | --- |
| `hotel_room_type` | 房型（基准价、床型、面积、可住人数、设施） |
| `hotel_room` | 房间（房号、楼层、房态 0空闲/1已预订/2在住/3维修/4待清扫） |
| `hotel_price_calendar` | 房价日历（房型+日期唯一，source：0基准价/1策略/2手工） |
| `hotel_price_policy` | 动态房价策略（日期区间、星期、按比例或按金额、优先级） |
| `hotel_order` | 订单（支付状态 + 订单状态 + 支付方式/交易号） |
| `hotel_guest` | 住客档案（关联 sys_user，散客可空） |
| `hotel_checkin` | 入住记录（押金、预计/实际退房、人脸核验标记） |
| `hotel_stay_change` | 换房/续住变更记录（类型 1换房/2续住、差价） |
| `hotel_payment` | 支付流水（支付单号、状态、回调原文） |

演示数据：5 个房型、15 间房、未来 90 天房价（周五周六自动上浮 20%）、2 条房价策略。

### 2.2 菜单与角色

菜单 ID `2000~2130`：

- `2000 酒店管理`（管理员/前台）
  - 2010 房型管理、2020 房间管理、2030 房价日历、2040 房价策略
  - 2050 订单管理、2060 入住管理、2070 房态图、2080 报表统计、2090 住客管理
- `2100 酒店服务`（住客）
  - 2110 房型预订、2120 我的订单、2130 个人中心

角色：

| role_id | role_key | 说明 |
| --- | --- | --- |
| 9001 | `guest` | 住客（自助注册默认授予该角色） |
| 9002 | `reception` | 前台员工 |
| 9003 | `hotel_admin` | 酒店管理员 |

演示账号（密码均为 `admin123`）：

| 账号 | 角色 |
| --- | --- |
| `guest01` | 住客 |
| `reception` | 前台 |
| `hoteladmin` | 酒店管理员 |
| `admin` | 超级管理员（已有，可看全部） |

字典：`hotel_room_status`、`hotel_order_status`、`hotel_pay_status`、`hotel_bed_type`、`hotel_change_type`。

自助注册开关：脚本已把 `sys_config` 的 `sys.account.registerUser` 改为 `true`。

## 3. 接口清单

> 通过网关调用时，路径前加 `/system`，例如 `POST /system/hotel/order/create`。
> 标注「登录」的接口只要求登录，不校验具体权限。

### 3.1 住客

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | `/auth/register` | 白名单 | 注册（用户+住客角色），需开启注册开关 |
| GET | `/hotel/roomType/booking` | 登录 | 可预订房型列表 |
| GET | `/hotel/price/calendar?typeId&startDate&endDate` | 登录 | 房型房价日历 |
| POST | `/hotel/order/create` | 登录 | 下单（校验可售、按日历价算总价） |
| POST | `/hotel/pay/create?orderNo=` | 登录 | 发起支付，返回 mode/payNo/payUrl |
| POST | `/hotel/pay/mock/{payNo}/success` | 登录 | 模拟支付成功 |
| POST | `/hotel/pay/mock/{payNo}/fail` | 登录 | 模拟支付失败 |
| GET | `/hotel/pay/status/{orderNo}` | 登录 | 查询支付/订单状态 |
| GET | `/hotel/order/my` | 登录 | 我的订单 |
| GET | `/hotel/order/my/{orderNo}` | 登录 | 我的订单详情 |
| PUT | `/hotel/order/my/cancel/{orderId}` | 登录 | 取消自己的订单 |
| GET | `/hotel/guest/profile` | 登录 | 我的资料（无档案自动创建） |
| PUT | `/hotel/guest/profile` | 登录 | 保存资料 |
| GET | `/hotel/checkin/my` | 登录 | 我的入住记录 |

### 3.2 前台

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/hotel/room/statusBoard` | `hotel:room:status` | 房态图（房间+在住客人+预计退房） |
| GET | `/hotel/room/available/{typeId}` | `hotel:checkin:list` | 某房型空闲房间 |
| GET | `/hotel/checkin/list` | `hotel:checkin:list` | 入住记录列表 |
| GET | `/hotel/checkin/{checkinId}` | `hotel:checkin:list` | 入住详情 |
| GET | `/hotel/checkin/changes/{checkinId}` | `hotel:checkin:list` | 换房/续住历史 |
| POST | `/hotel/checkin` | `hotel:checkin:add` | 入住登记（校验订单已支付、房型匹配、房间空闲） |
| PUT | `/hotel/checkin/changeRoom` | `hotel:checkin:change` | 换房（原房转待清扫、新房在住、记差价） |
| PUT | `/hotel/checkin/extend` | `hotel:checkin:extend` | 续住（按日历价补收房费） |
| PUT | `/hotel/checkin/checkout` | `hotel:checkin:checkout` | 退房结账（房间转待清扫、订单转已退房） |
| PUT | `/hotel/room/status/{roomId}/{status}` | `hotel:room:edit` | 修改房态（维修/清扫完成） |
| GET | `/hotel/order/list` | `hotel:order:list` | 订单列表（可按状态/房型/日期筛选） |
| PUT | `/hotel/order/cancel?orderId&reason` | `hotel:order:cancel` | 取消订单 |

### 3.3 管理员

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET/POST/PUT/DELETE | `/hotel/roomType`（`/list`、`/{typeId}`） | `hotel:roomType:*` | 房型 CRUD |
| GET/POST/PUT/DELETE | `/hotel/room`（`/list`、`/{roomId}`） | `hotel:room:*` | 房间 CRUD |
| POST | `/hotel/price/generate?typeId&startDate&endDate` | `hotel:price:generate` | 按基准价+策略重算房价（不覆盖手工价） |
| PUT | `/hotel/price/set` | `hotel:price:edit` | 手工设置某天房价 |
| GET/POST/PUT/DELETE | `/hotel/pricePolicy`（`/list`、`/{policyId}`） | `hotel:pricePolicy:*` | 房价策略 CRUD |
| GET | `/hotel/order/{orderId}` | `hotel:order:query` | 订单详情 |
| PUT | `/hotel/order/refund/{orderId}` | `hotel:order:refund` | 退款 |
| POST | `/hotel/order/timeoutCancel` | `hotel:order:cancel` | 关闭超时未支付订单（30 分钟） |
| GET | `/hotel/guest/list`、`/{guestId}` | `hotel:guest:list` / `query` | 住客档案 |
| PUT | `/hotel/guest` | `hotel:guest:edit` | 修改住客档案 |
| GET | `/hotel/report/revenue?begin&end` | `hotel:report:view` | 按天营收（订单数/间夜/金额） |
| GET | `/hotel/report/occupancy?begin&end` | `hotel:report:view` | 按天入住率 |
| GET | `/hotel/report/summary` | 登录 | 首页概览（今日营收/在住/待入住/入住率） |

## 4. 支付

默认 `hotel.pay.mode=mock`，无需任何第三方配置即可跑通全流程：

1. `POST /hotel/order/create` → 拿到 `orderNo`
2. `POST /hotel/pay/create?orderNo=xxx` → 返回 `{mode:"mock", payNo:"P..."}`
3. 前端调用 `POST /hotel/pay/mock/{payNo}/success` → 订单变「已支付/待入住」

切到支付宝沙箱：在 Nacos 的 `application-dev.yml`（或 `ruoyi-system-dev.yml`）追加：

```yaml
hotel:
  pay:
    mode: alipay
    app-id: 你的沙箱APPID
    private-key: 应用私钥（PKCS8，单行、无换行）
    public-key: 支付宝公钥（单行）
    gateway: https://openapi-sandbox.dl.alipaydev.com/gateway.do
    # 本地联调：回调直连 system 服务，避免被网关鉴权拦截
    notify-url: http://127.0.0.1:9201/hotel/pay/notify
    return-url: http://localhost:80/hotel/pay/result
```

说明：

- 使用 `AlipaySignUtils` 自行做 RSA2 签名/验签，**没有引入 alipay-sdk**，避免依赖冲突。
- 异步通知接口 `POST /hotel/pay/notify` 不需要登录，但走网关会被鉴权过滤器拦下，所以 `notify-url`
  建议直接指向 `9201`（system 端口）；生产环境再改成网关白名单或内网地址。
- 退款目前只改业务状态，未调用支付宝退款接口。

## 5. 启动与验证

### 5.1 重启 system

当前 9201 上跑的仍是旧代码，必须停掉重启。

1. 停掉 IDEA 里的 `ruoyi-system`；
2. 清掉注册开关的 Redis 缓存（否则「注册未开启」）：
   ```powershell
   redis-cli del sys_config:sys.account.registerUser
   ```
   或者登录管理端 → 系统管理 → 参数设置 → 修改保存一次该参数。
3. 重启 `ruoyi-system`，日志里应出现 `Started RuoYiSystemApplication`。

> Mapper XML 在启动时解析，如果酒店模块 XML 有语法问题会直接启动失败，先看
> `logs/ruoyi-system/error.log`。

### 5.2 冒烟测试

```powershell
# 1) 住客登录
$body = '{"username":"guest01","password":"admin123"}'
$guest = (Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:8080/auth/login' -ContentType 'application/json' -Body $body).data.access_token

# 2) 查房型 / 查房价
Invoke-RestMethod -Uri 'http://127.0.0.1:8080/system/hotel/roomType/booking' -Headers @{Authorization="Bearer $guest"}
Invoke-RestMethod -Uri 'http://127.0.0.1:8080/system/hotel/price/calendar?typeId=100&startDate=2026-11-20&endDate=2026-11-22' -Headers @{Authorization="Bearer $guest"}

# 3) 下单 + 模拟支付
$order = Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:8080/system/hotel/order/create' -Headers @{Authorization="Bearer $guest"} -ContentType 'application/json' -Body '{"typeId":100,"checkInDate":"2026-11-20","checkOutDate":"2026-11-22","roomCount":1,"guestNum":2,"contactName":"张三","contactPhone":"13800000001"}'
$orderNo = $order.data.orderNo
$pay = Invoke-RestMethod -Method Post -Uri "http://127.0.0.1:8080/system/hotel/pay/create?orderNo=$orderNo" -Headers @{Authorization="Bearer $guest"}
$payNo = $pay.data.payNo
Invoke-RestMethod -Method Post -Uri "http://127.0.0.1:8080/system/hotel/pay/mock/$payNo/success" -Headers @{Authorization="Bearer $guest"}

# 4) 前台登录 → 房态图 → 入住登记（roomId 从 3) 的空闲房接口取）
$front = (Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:8080/auth/login' -ContentType 'application/json' -Body '{"username":"reception","password":"admin123"}').data.access_token
Invoke-RestMethod -Uri 'http://127.0.0.1:8080/system/hotel/room/statusBoard' -Headers @{Authorization="Bearer $front"}
```

### 5.3 业务状态机

- 订单：0待支付 → 1待入住 → 2已入住 → 3已退房；4已取消、5已超时
- 支付：0待支付 → 1已支付 / 2已失败；订单取消已支付订单时置为已退款
- 房态：0空闲 → 2在住 → 4待清扫 → 0空闲（清扫完成）

## 6. 前端页面（已生成）

前端工程：`RuoYi-Cloud-Vue3-master`（Vue3 + Element Plus）。路由由后端菜单动态下发，
组件路径与 `sys_menu.component` 一一对应，所以只要文件放在 `src/views/hotel/...` 下即可被加载。

### 6.1 角色首页

`src/views/index.vue` 已改造为按角色渲染的首页（登录后默认进入）：

| 角色 | 首页内容 |
| --- | --- |
| 住客（`guest`） | 欢迎卡片 + 待支付/待入住/在住/历史统计 + 最近订单 + 「房型预订 / 我的订单 / 个人中心」入口 |
| 前台（`reception`） | 前台工作台 + 空闲/在住/待清扫/待入住统计 + 今日待入住订单 + 「入住登记 / 房态图 / 订单管理 / 住客档案」入口 |
| 管理员（`admin`、`hotel_admin`） | 经营概览（今日营收/在住/待入住/入住率）+ 快捷操作九宫格 + 今日待入住 |

> 判断依据是登录用户的角色 key，`admin` 视为超级管理员。

### 6.2 页面清单

| 角色 | 文件 | 功能 |
| --- | --- | --- |
| 管理 | [views/hotel/roomType/index.vue](../RuoYi-Cloud-Vue3-master/src/views/hotel/roomType/index.vue) | 房型增删改查、上架下架、基准价 |
| 管理 | [views/hotel/room/index.vue](../RuoYi-Cloud-Vue3-master/src/views/hotel/room/index.vue) | 房间增删改查、维修/清扫完成 |
| 管理 | [views/hotel/price/index.vue](../RuoYi-Cloud-Vue3-master/src/views/hotel/price/index.vue) | 房价日历、按策略重算、手工改价 |
| 管理 | [views/hotel/pricePolicy/index.vue](../RuoYi-Cloud-Vue3-master/src/views/hotel/pricePolicy/index.vue) | 动态房价策略（日期区间/星期/比例或金额/优先级） |
| 前台 | [views/hotel/roomStatus/index.vue](../RuoYi-Cloud-Vue3-master/src/views/hotel/roomStatus/index.vue) | 房态图（按楼层卡片、颜色区分房态） |
| 前台 | [views/hotel/checkin/index.vue](../RuoYi-Cloud-Vue3-master/src/views/hotel/checkin/index.vue) | 入住登记、换房、续住、退房结账、变更记录 |
| 前台/管理 | [views/hotel/order/index.vue](../RuoYi-Cloud-Vue3-master/src/views/hotel/order/index.vue) | 订单列表/详情、取消、退款、关闭超时订单 |
| 前台/管理 | [views/hotel/guest/index.vue](../RuoYi-Cloud-Vue3-master/src/views/hotel/guest/index.vue) | 住客档案列表与编辑 |
| 管理 | [views/hotel/report/index.vue](../RuoYi-Cloud-Vue3-master/src/views/hotel/report/index.vue) | 营收报表、入住率报表、首页概览 |
| 住客 | [views/hotel/booking/index.vue](../RuoYi-Cloud-Vue3-master/src/views/hotel/booking/index.vue) | 选日期 → 房型卡片 → 每晚价格明细 → 下单 |
| 住客 | [views/hotel/myOrder/index.vue](../RuoYi-Cloud-Vue3-master/src/views/hotel/myOrder/index.vue) | 我的订单、模拟支付/支付宝跳转、取消、详情 |
| 住客 | [views/hotel/profile/index.vue](../RuoYi-Cloud-Vue3-master/src/views/hotel/profile/index.vue) | 个人资料保存、我的入住记录 |

统一 API 封装：`src/api/hotel.js`（所有请求走 `/system/hotel/**`）。

### 6.3 启动前端

```powershell
cd RuoYi-Cloud-Vue3-master
npm install          # 首次
npm run dev          # http://localhost:80
```

- Vite 已把 `/dev-api` 代理到 `http://localhost:8080`（网关），所以后端要全部启动。
- 校验构建：`npm run build:prod`，已通过（1996 modules，`✓ built in 14.67s`）。

### 6.4 登录与身份识别

登录页只有一个账号/密码表单，**没有身份选择按钮**：登录成功后由后端返回的角色自动判定身份，
再由路由守卫把用户送到对应的工作台。

| 账号角色 key | 识别结果 | 登录后落地页 |
| --- | --- | --- |
| `guest` | 住客 | `/hotelService/booking`（房型预订） |
| `reception` | 前台员工 | `/hotel/roomStatus`（房态图） |
| `admin`、`hotel_admin` | 管理员 | `/hotel/report`（报表统计） |

实现要点：

- 身份来源是 `sys_user_role` 关联的角色（登录时 `LoginInfo.roles` 已经带上），不依赖前端选择；
- [permission.js](../RuoYi-Cloud-Vue3-master/src/permission.js) 的守卫在首次拉取用户信息、生成动态路由后，
  若目标是根路径 `/`，按 `homePathByRoles()` 重定向到对应工作台；刷新/深链不会打断；
- 菜单与接口权限仍由角色决定：住客只有「酒店服务」，前台只有房态/入住/订单/住客，管理员是「酒店管理」全量；
  手输其它角色地址会因动态路由未注册而 404，接口层还有 `@RequiresPermissions` 兜底；
- 后端 `loginType` 校验保留为兼容能力（前端不再传，传了才校验）。

**账号区分标记**：使用 `sys_user.user_type`（若依原有字段，无需改表结构）

| 值 | 含义 | 写入方式 |
| --- | --- | --- |
| `00` | 系统用户 | 默认值 |
| `01` | 住客 | 自助注册自动写入；管理员建号时按角色推导 |
| `02` | 前台员工 | 按分配的角色自动推导 |
| `03` | 酒店管理员 | 按分配的角色自动推导 |

- 后端 [SysUserServiceImpl.resolveUserType](../ruoyi-modules/ruoyi-system/src/main/java/com/ruoyi/system/service/impl/SysUserServiceImpl.java)
  在新增/修改用户时按 `roleIds` 推导类型，注册时固定为 `01`；
- `SysUserMapper.xml` 的查询/新增/修改已补齐 `user_type`；
- 系统管理 → 用户管理 列表新增「用户类型」列与筛选条件，字典 `hotel_user_type` 可维护。

### 6.5 注册（仅住客）

登录页有「注册住客账号」入口，弹窗填写账号/密码/确认密码/**验证码**：

- 验证码不是可选的前端装饰：网关的 `ValidateCodeFilter` 会对 `/auth/login` **和 `/auth/register`**
  都调用 `checkCaptcha(code, uuid)`，缺失就报「验证码不能为空」；
  所以注册弹窗会调用 `/code` 拿图，提交时带上 `code` 与 `uuid`，
  失败后自动刷新验证码（验证码在网关校验时已被消费）；
- 后端 `SysUserServiceImpl.registerUser` 给新用户绑定 `guest`（角色 9001）并标记 `user_type='01'`，
  因此**注册出来的一定是住客**，没有注册员工或管理员的入口；
- 注册开关取 `sys_config` 的 `sys.account.registerUser`（SQL 已置 true）。
  `SysConfigServiceImpl` 带 `@PostConstruct` 会在 system 启动时把配置刷进 Redis，
  所以**重启一次 ruoyi-system 即生效**；若仍提示未开启，再执行
  `redis-cli del sys_config:sys.account.registerUser`；
- 注册成功后回填账号到登录框；
- 独立的 `/register` 页面保留（本身已带验证码），配色与登录页一致。

### 6.6 角色配色

配色由 [utils/hotelTheme.js](../RuoYi-Cloud-Vue3-master/src/utils/hotelTheme.js) 统一管理，
登录成功后在路由守卫里按角色写入 `<html data-hotel-theme="...">`，并同步 Element Plus 主色：

| 主题 | 角色 | 主色 | 页面底色 | 效果 |
| --- | --- | --- | --- | --- |
| `yellow` | 住客、登录/注册页 | `#D9A441` | `#FFFCF5` | 柔和黄白 |
| `blue` | 前台 `reception` | `#409EFF` | `#F6FAFF` | 蓝白 |
| `green` | 管理员 `admin` / `hotel_admin` | `#3E9B4F` | `#F5FBF6` | 绿白 |

配套改动：

- 侧边栏默认改为浅色（`settings.js` 的 `sideTheme: 'theme-light'`），呈现「白底 + 主题色」；
- [assets/styles/hotel-theme.scss](../RuoYi-Cloud-Vue3-master/src/assets/styles/hotel-theme.scss)
  统一控制页面底色、导航栏、卡片圆角、表头底色、菜单选中态；
- 首页三块 hero 区域颜色与主题一致（住客暖黄、前台蓝、管理员绿）。

## 7. 续住 / 退房申请与住客评价

### 7.1 数据库（已加入 `hotel_20261118.sql`）

| 表 | 说明 |
| --- | --- |
| `hotel_stay_request` | 住客续住/退房申请：类型、原/新退房时间、续住晚数、续住房费、支付状态与单号、申请状态 |
| `hotel_review` | 住客评价：`checkin_id` 唯一（一次入住一条）、1-5 星评分、文字评论、匿名标记，以及管理员回复（`reply_content` / `reply_by` / `reply_time`） |

住客信息只保留**姓名与联系电话**：`hotel_guest`、`hotel_checkin` 的 `id_card` 字段已删除，
入住登记和订单下单都只要求姓名 + 电话（后端也做了必填校验）。

菜单：`2095 评价管理`（`hotel:review:list`）、`2096 评价查询`（`hotel:review:query`）、
`2097 评价回复`（`hotel:review:reply`），**只授权给酒店管理员角色 9003**，前台角色 9002 没有该菜单；
住客端新增 `2140 酒店评论区`（`hotel:review:public`），授权给住客角色 9001。
平台仍然不提供删除评分/评论的接口与按钮。

### 7.2 住客流程

- 入口一：「个人中心 → 我的入住记录」；入口二：「我的订单」中已退房订单的「去评价」按钮（跳转个人中心）
- 已退房且未评价的记录会打上「待评价」标签，页面顶部提示还有几条待评价
- **在住**记录：`申请续住`、`申请退房`
  - 续住：选择新的退房日期 → 后端按日历价 × 房间数计算续住房费并生成待支付申请 →
    弹窗模拟支付成功 → 自动延长入住、更新订单金额与退房日期、写入续住记录
  - 退房：确认后立即完成退房（房间转待清扫、订单转已退房），随后自动弹出评价窗口
- **已退房**记录：`评价 / 查看`
  - 五星评分（1-5 星）+ 可选文字评论（≤500 字），提交后匿名展示；
    已评价的入住再次打开为只读查看，并可看到管理员的回复

### 7.3 接口

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | `/hotel/stayRequest/extend` | 登录 | 申请续住，返回金额与支付单号 |
| POST | `/hotel/stayRequest/checkout` | 登录 | 申请退房（记录申请并完成退房） |
| POST | `/hotel/stayRequest/{requestId}/pay` | 登录 | 续住房费支付信息（模拟支付） |
| POST | `/hotel/stayRequest/mock/{payNo}/success` | 登录 | 模拟支付成功并自动续住 |
| GET | `/hotel/stayRequest/my` | 登录 | 我的申请记录 |
| POST | `/hotel/review` | 登录 | 退房后提交评分与评论 |
| GET | `/hotel/review/my` | 登录 | 我的全部评价（个人中心标记已评价/待评价） |
| GET | `/hotel/review/my/{checkinId}` | 登录 | 查看某次入住的评价（含管理员回复） |
| GET | `/hotel/review/summary` | 登录 | 总评分（平均分 + 评价数） |
| GET | `/hotel/review/list` | `hotel:review:list` | 管理员评价列表（只读） |
| GET | `/hotel/review/public` | 登录 | 酒店评论区：分页浏览所有住客评价与管理员回复（匿名） |
| PUT | `/hotel/review/reply` | `hotel:review:reply` | 管理员回复评价 |

总评分也会展示在住客的「房型预订」页顶部，便于下单前参考。

### 7.4 前端页面

- [个人中心](../RuoYi-Cloud-Vue3-master/src/views/hotel/profile/index.vue)：续住/退房/评价入口与弹窗，显示待评价提示与管理员回复
- [酒店评论区](../RuoYi-Cloud-Vue3-master/src/views/hotel/reviews/index.vue)：住客端独立评论区，顶部大号综合评分 + 星级筛选 + 匿名评价列表（含酒店回复）
- [评价管理](../RuoYi-Cloud-Vue3-master/src/views/hotel/review/index.vue)：综合评分卡片 + 匿名评价列表 + 回复（提供「感谢好评」「致歉整改」两个快捷模板）
- [房型预订](../RuoYi-Cloud-Vue3-master/src/views/hotel/booking/index.vue)：顶部展示综合评分，可跳转评论区

> 现有数据库升级（不要重跑整个脚本，避免清空业务数据）：
> - 新增 `hotel_stay_request`、`hotel_review` 两张表
> - `hotel_review` 增加 `reply_content` / `reply_by` / `reply_time` 三列
> - `hotel_guest`、`hotel_checkin` 删除 `id_card` 列
> - 菜单 `2095/2096/2097` 及 `sys_role_menu(9003, 2095/2096/2097)` 授权
> - 住客菜单 `2140 酒店评论区` 及 `sys_role_menu(9001, 2140)` 授权

## 8. 待办 / 已知限制

1. 订单超时关闭目前是管理员在订单页点「关闭超时订单」，可以挂到 `ruoyi-job` 定时任务上。
2. 下单只做「可售房间数」校验，不预占具体房间；房间在入住登记时才分配。
3. 换房差价按「两房型基准价差 × 剩余晚数」估算，未使用日历价。
4. 支付回调地址直连 system 服务，生产环境建议加网关白名单后改为网关地址。
5. 前端为「基础可用」版本：没有接入人脸识别/证件扫描硬件，人脸核验目前是手工开关。
6. 续住房费目前走系统内模拟支付；如要接支付宝，需要给 `hotel_stay_request` 的支付单号补一套回调处理。
7. 住客评价匿名展示，管理员只能回复不能删除；`hotel_review.user_id` 不参与列表查询，避免从接口还原住客身份。

## 9. 2026-12-08 增量改造（智能助手能力补全）

> 目标：为住客 / 前台 / 管理员三类智能助手补齐后端能力与权限边界。
> **不要重跑 `hotel_20261118.sql`**，只执行 `sql/hotel_20261208.sql`（可重复执行）。

### 9.1 新增接口

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/hotel/roomType/availability?checkInDate&checkOutDate` | 登录 | 按日期区间查各房型可售间数、总价、平均每晚价（住客与前台共用） |
| GET | `/hotel/checkin/precheck/{orderId}` | `hotel:checkin:list` | 入住预检：只读校验能否办理入住，返回原因与可分配房间 |
| GET | `/hotel/stayRequest/list` | `hotel:stayRequest:list` | 前台/管理员查看住客续住、退房申请（可按 requestType、status 筛选） |
| GET | `/hotel/faq/list` | 登录 | 住客端上架政策问答 |
| GET | `/hotel/faq/search?keyword=` | 登录 | 关键词检索上架问答（问题/关键词/答案三处模糊匹配） |
| GET | `/hotel/faq/manage/list` | `hotel:faq:query` | 管理端全部问答（含下架） |
| GET | `/hotel/faq/{faqId}` | `hotel:faq:query` | 问答详情 |
| POST / PUT / DELETE | `/hotel/faq` | `hotel:faq:add` / `edit` / `remove` | 政策问答维护 |

**可售口径**：`可售间数 = 房型房间总数 - 该时段已支付预订/在住占用间数`，与下单校验
（`HotelOrderService.countAvailable`）完全一致。本系统下单不预占具体房间，因此该接口**不返回房间号**；
"某个具体房间某天是否空闲"在当前数据模型下无法回答，只能答"该房型当天还剩几间"。
若后续需要房间级问询，必须让下单/预订绑定 `room_id`。

### 9.2 权限修复

`GET /hotel/report/summary` 原先只要求登录，返回体含 `todayRevenue`、`occupancyRate`，
住客账号可直接看到酒店今日营收。现补充 `@RequiresPermissions("hotel:report:view")`，
仅酒店管理员与超管可访问。

前端 `views/index.vue` 中该方法只在管理员分支调用，前台与住客首页用 `statusBoard` / `myOrders`，
因此不受影响。

### 9.3 数据库变更

`sql/hotel_20261208.sql`：

- 新增 `hotel_faq` 政策问答表（分类、问题、答案、关键词、排序、上下架），并写入 14 条示例素材；
  **示例内容需按酒店实际政策修改**；
- 新增权限菜单：`2065 续住退房申请`（`hotel:stayRequest:list`）、
  `2150~2153 政策问答查询/新增/修改/删除`（`hotel:faq:*`）；
- 角色授权：前台 `9002` 获得 `2065`；酒店管理员 `9003` 获得 `2065` 与 `2150~2153`。

### 9.4 部署步骤

1. 在 `ry-cloud` 库执行 `sql/hotel_20261208.sql`；
2. 重启 `ruoyi-system`（Mapper XML 在启动时解析，新增了 `HotelFaqMapper.xml`）；
3. 已登录账号重新登录一次，刷新权限缓存；
4. 如需在页面维护政策问答，可后续补 `hotel/faq` 管理页；当前仅提供接口，也可直接改 `hotel_faq` 表。

### 9.5 文件清单

新增：
- `ruoyi-modules/ruoyi-system/.../hotel/domain/HotelFaq.java`
- `ruoyi-modules/ruoyi-system/.../hotel/domain/vo/HotelAvailabilityVo.java`
- `ruoyi-modules/ruoyi-system/.../hotel/domain/vo/CheckinPrecheckVo.java`
- `ruoyi-modules/ruoyi-system/.../hotel/mapper/HotelFaqMapper.java`
- `ruoyi-modules/ruoyi-system/.../hotel/service/HotelFaqService.java`
- `ruoyi-modules/ruoyi-system/.../hotel/controller/HotelFaqController.java`
- `ruoyi-modules/ruoyi-system/src/main/resources/mapper/hotel/HotelFaqMapper.xml`
- `sql/hotel_20261208.sql`

修改：
- `hotel/service/HotelOrderService.java`（新增 `availability`）
- `hotel/controller/HotelRoomTypeController.java`（新增 `/availability`）
- `hotel/service/HotelCheckinService.java`（新增 `precheck` + 状态文案方法）
- `hotel/controller/HotelCheckinController.java`（新增 `/precheck/{orderId}`）
- `hotel/controller/HotelStayRequestController.java`（新增 `/list`）
- `hotel/controller/HotelReportController.java`（`summary` 补权限）
- `RuoYi-Cloud-Vue3-master/src/api/hotel.js`（新增对应 API 封装）


---

## 10. 智能助手（DeepSeek）

住客、前台、酒店管理员三个身份共用一套助手接口，**角色由后端根据登录账号判定**，前端不传角色，也无法指定。

### 10.1 角色与能力边界

| 身份 | 可用工具（各 3 个） | 能问什么 | 明确不能做的 |
| --- | --- | --- | --- |
| 住客 `guest` | `query_room_availability`、`query_my_orders`、`search_hotel_policy` | 某日期各房型余量与价格、房型推荐、我的订单进度、早餐/押金/退房等政策 | 看别人订单、看营收、看成本、改单退单 |
| 前台 `reception` | `query_room_status_board`、`query_pending_checkin_orders`、`query_room_availability` | 当前房态总览、今日/某日待入住订单、未来某段日期余量 | 定价策略、营收分析、成本数据 |
| 管理员 `hotel_admin` / `admin` | `query_business_overview`、`query_price_setting`、`query_room_availability` | 区间营收与入住率、现有房价策略、调价建议 | 住客个人隐私信息 |

工具白名单在 `HotelAssistantToolService#allowed` 里再做一次校验：即使模型被诱导调用越权工具，也会被拒绝。

### 10.2 接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/hotel/assistant/chat` | 提问，body `{sessionId, message}`，返回 `{sessionId, answer, source, tools}` |
| GET | `/hotel/assistant/suggestions` | 进入页面的 3 条推荐提问（按角色返回） |
| GET | `/hotel/assistant/usage` | 今日 token 用量与预算，便于观察成本 |
| POST | `/hotel/assistant/reset?sessionId=` | 清空会话 |

四个接口都需要权限 `hotel:assistant:chat`。

`source` 取值：`rule` 规则直答、`cache` 缓存命中、`ai` 模型生成、`fallback` 降级提示。

### 10.3 一次对话的处理链路（省钱的关键）

1. **规则直答（0 token）**：政策关键词命中 FAQ 直接返回答案；住客消息里带明确日期且问“房/空/剩/价”时，直接查库拼装口语化回答；前台问“房态”“待入住”时直接返回统计。命中即结束，不调模型。
2. **答案缓存（0 token）**：键 = 角色 + 用户 + 问题 + 槽位，默认 60 秒内同问题复用上次答案。
3. **大模型**：按角色取 3 个工具，最多 2 轮工具调用（第 3 次强制收口，不再给工具），`max_tokens` 400。

配套的省钱设计：

- **工具返回值是压扁的短文本**（如 `标准大床房 剩2间 均308元/晚 可住2人`），不是完整 JSON，模型读几百字而不是几千字；
- **槽位记忆**：`checkInDate/checkOutDate` 存在会话里，用户说“那再加一晚”不用重述日期，也不用把整段历史重新喂一遍；
- **历史只留结论**：最近 6 条（3 轮）纯文本，工具原始返回不落历史；
- **前缀稳定**：system prompt 与 tools 完全静态、不含日期，`今天 yyyy-MM-dd`、槽位这些动态信息放在 user 消息里，从而命中 DeepSeek 的 prefix cache（缓存命中的输入价格约为未命中的 1/10）；
- **模型分层**：`model` 给住客/前台（快且便宜），`model-admin` 可换 `deepseek-reasoner` 做经营分析；
- **日预算兜底**：`daily-token-budget` 用 Redis 累计当日用量，超限后只返回提示，不再调模型（`0` 表示不限制）。

### 10.4 配置

`ruoyi-modules/ruoyi-system/src/main/resources/application.yml` 已写入默认值，也可在 Nacos 的 `ruoyi-system-dev.yml` 覆盖：

```yaml
hotel:
  ai:
    enabled: true
    base-url: https://api.deepseek.com/v1
    api-key: "${HOTEL_AI_API_KEY:}"   # 环境变量优先；默认值可直接填在这里，但不要提交到公开仓库
    model: deepseek-chat
    model-admin: deepseek-chat
    max-tokens: 400
    temperature: 0.3
    timeout-seconds: 40
    history-limit: 6
    max-tool-rounds: 2
    answer-cache-seconds: 60
    session-timeout-minutes: 30
    daily-token-budget: 500000
```

**API Key 为空时不会报错**：规则直答照常工作，其余提问返回“请配置 API Key”的提示。所以先在无 Key 状态下验证菜单、页面和规则问答，再填 Key 验证模型问答。

**实测记录（2026-12-08，已用项目 Key 跑通）**

- 该 Key 可见模型：`deepseek-chat`（别名，实际解析到 `deepseek-flash`）、`deepseek-flash`、`deepseek-v4-pro`；`deepseek-chat` 支持工具调用，当前配置直接可用。
- 住客一次完整问答（模型规划 → 1 次工具调用 → 组织回答）：输入约 1379 token、输出约 158 token。折算下来一次问答在千级 token 量级，规则直答和缓存命中则是 0。
- 管理员一次问答首轮：输入 451 token、输出 105 token，模型正确识别“下周”为 2026-12-09~12-15 并同时调用了营收与房价两个工具。
- `deepseek-v4-pro` 是推理模型：`max-tokens: 400` 时推理过程会吃满预算，`finish_reason=length`、`content` 为空。所以 `model-admin` 默认也用 `deepseek-chat`；若要换 v4-pro，必须同步把 `max-tokens` 提到 1500 以上，费用也会明显上升。
- 代码已针对这种情况加了兜底：模型返回空内容且 `finish_reason=length` 时，回复“回答被长度限制截断了，可以问得更具体一点”，而不是含糊地说“没查到”。

推荐用环境变量注入，迁移到别的电脑时只改环境变量、不动代码：

```bash
# Windows PowerShell
$env:HOTEL_AI_API_KEY="sk-xxxx"
# Linux
export HOTEL_AI_API_KEY="sk-xxxx"
```

### 10.5 部署步骤

1. 在 `ry-cloud` 库执行 `sql/hotel_20261209_assistant.sql`（新增菜单 2155 住客端、2156 员工端，并授权给 9001/9002/9003）；
2. 设置环境变量 `HOTEL_AI_API_KEY`，或在 `application.yml` 里填 `hotel.ai.api-key`；
3. 重启 `ruoyi-system`；
4. 已登录账号**退出重新登录**，刷新菜单与权限缓存；
5. 验证路径：住客登录后侧边栏「酒店服务 → 智能助手」，前台/管理员「酒店管理 → 智能助手」；
6. 先点推荐问题（走规则/模型），再看 `GET /hotel/assistant/usage` 的 token 消耗是否符合预期。

### 10.6 已知边界

- **可售只到房型级**：下单不预占具体房间，房间在入住登记时才分配，因此无法回答“301 房某天是否空闲”，只能回答“该房型当天还剩几间”；这一点在 `HotelAvailabilityVo` 的注释里也写明了。
- **政策问答用关键词匹配**：`hotel_faq` 只有十几条，用 SQL 模糊匹配足够，没有上向量库；条目多了再考虑。
- **模型输出仅供参考**：调价建议必须由管理员在房价策略页人工确认后生效，助手不做任何写操作。
- **两个菜单共用同一页面**：`sys_menu.route_name` 分别设为 `GuestAssistant` / `StaffAssistant`，避免 RuoYi 按 path 生成同名路由（vue-router 重名会互相覆盖）。

### 10.7 文件清单

新增：

- `ruoyi-modules/ruoyi-system/.../hotel/assistant/config/HotelAiProperties.java`
- `ruoyi-modules/ruoyi-system/.../hotel/assistant/domain/AssistantSession.java`
- `ruoyi-modules/ruoyi-system/.../hotel/assistant/domain/AssistantMessage.java`
- `ruoyi-modules/ruoyi-system/.../hotel/assistant/domain/AssistantChatForm.java`
- `ruoyi-modules/ruoyi-system/.../hotel/assistant/domain/AssistantReplyVo.java`
- `ruoyi-modules/ruoyi-system/.../hotel/assistant/service/HotelAssistantToolService.java`
- `ruoyi-modules/ruoyi-system/.../hotel/assistant/service/HotelAssistantService.java`
- `ruoyi-modules/ruoyi-system/.../hotel/assistant/controller/HotelAssistantController.java`
- `RuoYi-Cloud-Vue3-master/src/views/hotel/assistant/index.vue`
- `sql/hotel_20261209_assistant.sql`

修改：

- `ruoyi-modules/ruoyi-system/src/main/resources/application.yml`（新增 `hotel.ai` 配置块）
- `RuoYi-Cloud-Vue3-master/src/api/hotel.js`（新增 4 个接口封装）

## 11. 评论区 AI 口碑摘要

评论页顶部加一张「口碑速览」卡片：由 DeepSeek 把近期住客评价压成一段不超过 100 字的口碑概括，住客端与管理员端共用同一份结果。

**接口**

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/hotel/review/digest` | 登录即可 | 取摘要，命中缓存直接返回 |
| GET | `/hotel/review/digest/refresh` | `hotel:review:list` | 跳过缓存，强制重算（管理员） |

返回字段：`summary`、`total`、`avgScore`、`distribution`、`updatedAt`、`source`（`ai` / `cache` / `fallback` / `empty`）。

**怎么做到“动态”又不烧钱**

- 缓存键是 `hotel:review:digest:v1:{最新评价ID}:{评价总数}`，只要有新评价入库键就变，下次访问自动重算；没有新评价时一天最多生成几次。
- TTL 6 小时，纯 Redis，不落库（用户已确认）。
- 生成时只取最近 20 条**有文字**的评价（最近 14 条 + 最多 6 条低分，避免只看到好评），每条截断 60 字，并先抹掉手机号与房号再送给模型。
- `max_tokens=220`、`temperature=0.4`；system prompt 固定，便于命中服务端 prefix cache。
- 模型不可用、超日预算或调用失败时，回落到规则模板（“共 N 条评价，均分 X，… 5星 a 条…”），卡片永远有内容，前端不需要处理空态。

**实测成本**（`deepseek-chat`，23 条评价的统计 + 15 条片段）

- 输入 325 token、输出 50 token，合计 375 token/次。
- 输出示例：「整体口碑偏正面，均分4.2、五星居多。亮点是房间干净舒适、早餐丰富、位置便利且服务热情。最需改进的是隔音与热水稳定性，个别入住办理和异味处理也拖慢体验。」
- 按每天 4 次重算估算，一天约 1500 token，费用可以忽略。

**新增文件**

- `ruoyi-modules/ruoyi-system/src/main/java/com/ruoyi/system/hotel/service/HotelReviewDigestService.java`
- `ruoyi-modules/ruoyi-system/src/main/java/com/ruoyi/system/hotel/assistant/service/DeepSeekClient.java`（共享客户端，智能助手与口碑摘要共用）

**修改文件**

- `ruoyi-modules/ruoyi-system/src/main/java/com/ruoyi/system/hotel/controller/HotelReviewController.java`（新增两个 digest 接口）
- `ruoyi-modules/ruoyi-system/src/main/java/com/ruoyi/system/hotel/assistant/service/HotelAssistantService.java`（改为委托共享客户端）
- `RuoYi-Cloud-Vue3-master/src/api/hotel.js`（新增 `reviewDigest` / `refreshReviewDigest`）
- `RuoYi-Cloud-Vue3-master/src/views/hotel/reviews/index.vue`（住客端顶部卡片）
- `RuoYi-Cloud-Vue3-master/src/views/hotel/review/index.vue`（管理员端顶部卡片 + 重新生成按钮）

**无需新增 SQL**，摘要完全走 Redis 缓存。
