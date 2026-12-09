SET NAMES utf8mb4;

-- ============================================================
-- 酒店管理系统 业务库脚本（执行库：ry-cloud）
--
-- 执行顺序（新机器搭建）：
--   1) ry_20260417.sql        —— 若依基础表（sys_user / sys_role / sys_menu ...）
--   2) ry_config_20260818.sql —— Nacos 配置库（ry-config），导入后启动 Nacos
--   3) 本文件                  —— 酒店业务表 + 菜单权限 + 角色 + 演示账号 + 字典
--
-- 本文件内容：
--   - 9 张 hotel_* 业务表与演示数据（房型/房间/房价日历）
--   - 菜单 2000~2130（酒店管理 / 酒店服务）
--   - 角色 9001 住客 / 9002 前台员工 / 9003 酒店管理员，及角色菜单授权
--   - 演示账号 guest01 / reception / hoteladmin（密码 admin123）
--   - 业务字典、自助注册开关（sys.account.registerUser = true）
--
-- 说明：住客、前台、管理员的账号隔离依靠角色（guest / reception / hotel_admin），
--       登录入口由 ruoyi-auth 的 loginType 校验，无需额外的用户字段。
-- ============================================================

-- ----------------------------
-- 1、房型表
-- ----------------------------
drop table if exists hotel_room_type;
create table hotel_room_type (
  type_id        bigint(20)    not null auto_increment    comment '房型ID',
  type_name      varchar(64)   not null                   comment '房型名称',
  type_code      varchar(32)   default ''                 comment '房型编码',
  bed_type       char(1)       default '1'                comment '床型（1大床 2双床 3上下铺）',
  area           decimal(6,2)  default 0                  comment '面积（㎡）',
  max_occupancy  int(4)        default 2                  comment '最大入住人数',
  base_price     decimal(10,2) not null                   comment '基准价（元/晚）',
  facilities     varchar(500)  default ''                 comment '设施（逗号分隔）',
  cover_image    varchar(255)  default ''                 comment '封面图',
  description    varchar(1000) default ''                 comment '房型描述',
  sort           int(4)        default 0                  comment '排序',
  status         char(1)       default '0'                comment '状态（0上架 1下架）',
  del_flag       char(1)       default '0'                comment '删除标志（0存在 2删除）',
  create_by      varchar(64)   default ''                 comment '创建者',
  create_time    datetime                                 comment '创建时间',
  update_by      varchar(64)   default ''                 comment '更新者',
  update_time    datetime                                 comment '更新时间',
  remark         varchar(500)  default null               comment '备注',
  primary key (type_id),
  unique key uk_type_name (type_name)
) engine=innodb auto_increment=100 comment='酒店房型表';

-- ----------------------------
-- 2、房间表
-- ----------------------------
drop table if exists hotel_room;
create table hotel_room (
  room_id      bigint(20)   not null auto_increment    comment '房间ID',
  room_no      varchar(16)  not null                   comment '房间号',
  floor        int(4)       default 1                  comment '楼层',
  type_id      bigint(20)   not null                   comment '房型ID',
  status       char(1)      default '0'                comment '房态（0空闲 1已预订 2在住 3维修 4待清扫）',
  del_flag     char(1)      default '0'                comment '删除标志（0存在 2删除）',
  create_by    varchar(64)  default ''                 comment '创建者',
  create_time  datetime                                comment '创建时间',
  update_by    varchar(64)  default ''                 comment '更新者',
  update_time  datetime                                comment '更新时间',
  remark       varchar(500) default null               comment '备注',
  primary key (room_id),
  unique key uk_room_no (room_no),
  key idx_room_type (type_id)
) engine=innodb auto_increment=100 comment='酒店房间表';

-- ----------------------------
-- 3、房价日历表（房型 + 日期 的唯一价格）
-- ----------------------------
drop table if exists hotel_price_calendar;
create table hotel_price_calendar (
  price_id    bigint(20)    not null auto_increment    comment '主键',
  type_id     bigint(20)    not null                   comment '房型ID',
  price_date  date          not null                   comment '日期',
  price       decimal(10,2) not null                   comment '当日价格',
  source      char(1)       default '0'                comment '价格来源（0基准价 1策略 2手工）',
  create_time datetime                                 comment '创建时间',
  update_time datetime                                 comment '更新时间',
  primary key (price_id),
  unique key uk_type_date (type_id, price_date)
) engine=innodb comment='酒店房价日历表';

-- ----------------------------
-- 4、动态房价策略表
-- ----------------------------
drop table if exists hotel_price_policy;
create table hotel_price_policy (
  policy_id    bigint(20)    not null auto_increment    comment '策略ID',
  policy_name  varchar(64)   not null                   comment '策略名称',
  type_id      bigint(20)    default null               comment '房型ID（空表示全部房型）',
  start_date   date          not null                   comment '开始日期',
  end_date     date          not null                   comment '结束日期',
  week_days    varchar(20)   default '1,2,3,4,5,6,7'    comment '生效星期（1-7，逗号分隔）',
  adjust_type  char(1)       default '1'                comment '调整方式（1按比例 2按金额）',
  adjust_value decimal(10,2) default 0                  comment '调整值（比例0.2=上浮20%，金额-50=减50）',
  priority     int(4)        default 0                  comment '优先级（值大者优先）',
  status       char(1)       default '0'                comment '状态（0启用 1停用）',
  create_by    varchar(64)   default ''                 comment '创建者',
  create_time  datetime                                 comment '创建时间',
  update_by    varchar(64)   default ''                 comment '更新者',
  update_time  datetime                                 comment '更新时间',
  remark       varchar(500)  default null               comment '备注',
  primary key (policy_id),
  key idx_policy_date (start_date, end_date)
) engine=innodb auto_increment=100 comment='酒店动态房价策略表';

-- ----------------------------
-- 5、订单表
-- ----------------------------
drop table if exists hotel_order;
create table hotel_order (
  order_id        bigint(20)    not null auto_increment    comment '订单ID',
  order_no        varchar(32)   not null                   comment '订单号',
  user_id         bigint(20)    not null                   comment '住客用户ID（sys_user.user_id）',
  type_id         bigint(20)    not null                   comment '房型ID',
  room_id         bigint(20)    default null               comment '入住时分配的房间ID',
  check_in_date   date          not null                   comment '入住日期',
  check_out_date  date          not null                   comment '离店日期',
  nights          int(4)        default 1                  comment '晚数',
  room_count      int(4)        default 1                  comment '房间数',
  guest_num       int(4)        default 1                  comment '入住人数',
  contact_name    varchar(32)   default ''                 comment '联系人',
  contact_phone   varchar(20)   default ''                 comment '联系电话',
  total_amount    decimal(10,2) default 0                  comment '订单总额',
  pay_amount      decimal(10,2) default 0                  comment '实付金额',
  pay_status      char(1)       default '0'                comment '支付状态（0待支付 1已支付 2已退款）',
  order_status    char(1)       default '0'                comment '订单状态（0待支付 1待入住 2已入住 3已退房 4已取消 5已超时）',
  pay_type        varchar(20)   default ''                 comment '支付方式（alipay 支付宝沙箱 / mock 模拟）',
  pay_time        datetime                                 comment '支付时间',
  trade_no        varchar(64)   default ''                 comment '第三方交易号',
  cancel_time     datetime                                 comment '取消时间',
  cancel_reason   varchar(200)  default ''                 comment '取消原因',
  del_flag        char(1)       default '0'                comment '删除标志（0存在 2删除）',
  create_by       varchar(64)   default ''                 comment '创建者',
  create_time     datetime                                 comment '创建时间',
  update_by       varchar(64)   default ''                 comment '更新者',
  update_time     datetime                                 comment '更新时间',
  remark          varchar(500)  default null               comment '备注',
  primary key (order_id),
  unique key uk_order_no (order_no),
  key idx_order_user (user_id),
  key idx_order_type (type_id),
  key idx_order_date (check_in_date, check_out_date),
  key idx_order_status (order_status)
) engine=innodb auto_increment=1000 comment='酒店订单表';

-- ----------------------------
-- 6、住客档案表
-- ----------------------------
drop table if exists hotel_guest;
create table hotel_guest (
  guest_id     bigint(20)   not null auto_increment    comment '住客ID',
  user_id      bigint(20)   default null               comment '关联用户ID（散客可为空）',
  real_name    varchar(32)  default ''                 comment '真实姓名',
  phone        varchar(20)  default ''                 comment '手机号',
  gender       char(1)      default '0'                comment '性别（0男 1女 2未知）',
  birthday     date                                    comment '生日',
  address      varchar(200) default ''                 comment '地址',
  member_level varchar(20)  default 'normal'           comment '会员等级（normal/silver/gold）',
  del_flag     char(1)      default '0'                comment '删除标志（0存在 2删除）',
  create_by    varchar(64)  default ''                 comment '创建者',
  create_time  datetime                                comment '创建时间',
  update_by    varchar(64)  default ''                 comment '更新者',
  update_time  datetime                                comment '更新时间',
  remark       varchar(500) default null               comment '备注',
  primary key (guest_id),
  key idx_guest_user (user_id)
) engine=innodb auto_increment=100 comment='酒店住客档案表';

-- ----------------------------
-- 7、入住记录表
-- ----------------------------
drop table if exists hotel_checkin;
create table hotel_checkin (
  checkin_id     bigint(20)    not null auto_increment    comment '入住ID',
  order_id       bigint(20)    default null               comment '订单ID',
  guest_id       bigint(20)    default null               comment '住客ID',
  type_id        bigint(20)    default null               comment '房型ID',
  room_id        bigint(20)    default null               comment '房间ID',
  room_no        varchar(16)   default ''                 comment '房间号',
  check_in_time  datetime                                 comment '入住时间',
  check_out_time datetime                                 comment '预计退房时间',
  actual_out_time datetime                                comment '实际退房时间',
  deposit        decimal(10,2) default 0                  comment '押金',
  total_amount   decimal(10,2) default 0                  comment '入住期间房费',
  status         char(1)       default '0'                comment '状态（0在住 1已退房）',
  face_verified  char(1)       default '0'                comment '人脸核验（0未核验 1已核验）',
  operator       varchar(64)   default ''                 comment '经办人',
  del_flag       char(1)       default '0'                comment '删除标志（0存在 2删除）',
  create_by      varchar(64)   default ''                 comment '创建者',
  create_time    datetime                                 comment '创建时间',
  update_by      varchar(64)   default ''                 comment '更新者',
  update_time    datetime                                 comment '更新时间',
  remark         varchar(500)  default null               comment '备注',
  primary key (checkin_id),
  key idx_checkin_order (order_id),
  key idx_checkin_room (room_id),
  key idx_checkin_status (status)
) engine=innodb auto_increment=1000 comment='酒店入住记录表';

-- ----------------------------
-- 8、换房/续住记录表
-- ----------------------------
drop table if exists hotel_stay_change;
create table hotel_stay_change (
  change_id     bigint(20)    not null auto_increment    comment '变更ID',
  checkin_id    bigint(20)    not null                   comment '入住ID',
  change_type   char(1)       not null                   comment '变更类型（1换房 2续住）',
  old_room_id   bigint(20)    default null               comment '原房间ID',
  new_room_id   bigint(20)    default null               comment '新房间ID',
  old_check_out datetime                                 comment '原退房时间',
  new_check_out datetime                                 comment '新退房时间',
  amount        decimal(10,2) default 0                  comment '补收金额（换房差价/续住房费）',
  reason        varchar(200)  default ''                 comment '变更原因',
  operator      varchar(64)   default ''                 comment '经办人',
  create_time   datetime                                 comment '变更时间',
  primary key (change_id),
  key idx_change_checkin (checkin_id)
) engine=innodb auto_increment=100 comment='酒店换房续住记录表';

-- ----------------------------
-- 9、支付流水表
-- ----------------------------
drop table if exists hotel_payment;
create table hotel_payment (
  payment_id     bigint(20)    not null auto_increment    comment '支付ID',
  pay_no         varchar(32)   not null                   comment '支付单号',
  order_id       bigint(20)    not null                   comment '订单ID',
  order_no       varchar(32)   default ''                 comment '订单号',
  pay_type       varchar(20)   default 'mock'             comment '支付方式（alipay/mock）',
  amount         decimal(10,2) default 0                  comment '支付金额',
  status         char(1)       default '0'                comment '状态（0待支付 1成功 2失败 3已关闭）',
  trade_no       varchar(64)   default ''                 comment '第三方交易号',
  pay_time       datetime                                 comment '支付时间',
  notify_content text                                    comment '回调原文',
  create_time    datetime                                 comment '创建时间',
  update_time    datetime                                 comment '更新时间',
  primary key (payment_id),
  unique key uk_pay_no (pay_no),
  key idx_payment_order (order_id)
) engine=innodb auto_increment=1000 comment='酒店支付流水表';

-- ----------------------------
-- 10、住客续住/退房申请表
-- ----------------------------
drop table if exists hotel_stay_request;
create table hotel_stay_request (
  request_id    bigint(20)    not null auto_increment    comment '申请ID',
  checkin_id    bigint(20)    not null                   comment '入住ID',
  order_id      bigint(20)    default null               comment '订单ID',
  user_id       bigint(20)    not null                   comment '住客用户ID',
  request_type  char(1)       not null                   comment '申请类型（1续住 2退房）',
  old_check_out datetime                                 comment '原退房时间',
  new_check_out datetime                                 comment '新退房时间（续住）',
  nights        int(4)        default 0                  comment '续住晚数',
  amount        decimal(10,2) default 0                  comment '续住房费',
  pay_status    char(1)       default '0'                comment '支付状态（0未支付 1已支付）',
  pay_no        varchar(32)   default ''                 comment '支付单号',
  pay_type      varchar(20)   default ''                 comment '支付方式',
  pay_time      datetime                                 comment '支付时间',
  status        char(1)       default '0'                comment '申请状态（0待支付/待处理 1已完成 2已取消）',
  reason        varchar(200)  default ''                 comment '申请原因',
  handle_remark varchar(200)  default ''                 comment '处理说明',
  create_time   datetime                                 comment '申请时间',
  update_time   datetime                                 comment '更新时间',
  primary key (request_id),
  key idx_request_checkin (checkin_id),
  key idx_request_user (user_id),
  unique key uk_request_pay_no (pay_no)
) engine=innodb auto_increment=100 comment='酒店续住退房申请表';

-- ----------------------------
-- 11、住客评价表（退房后评分 + 文字评论）
-- ----------------------------
drop table if exists hotel_review;
create table hotel_review (
  review_id     bigint(20)    not null auto_increment    comment '评价ID',
  checkin_id    bigint(20)    not null                   comment '入住ID（一次入住一条评价）',
  order_id      bigint(20)    default null               comment '订单ID',
  user_id       bigint(20)    not null                   comment '住客用户ID',
  type_id       bigint(20)    default null               comment '房型ID',
  score         tinyint(4)    not null                   comment '评分（1-5 星）',
  content       varchar(500)  default ''                 comment '文字评论',
  anonymous     char(1)       default '1'                comment '匿名展示（1是 0否）',
  reply_content varchar(500)  default ''                 comment '管理员回复',
  reply_by      varchar(64)   default ''                 comment '回复人',
  reply_time    datetime                                 comment '回复时间',
  del_flag      char(1)       default '0'                comment '删除标志（0存在 2删除）',
  create_time   datetime                                 comment '评价时间',
  update_time   datetime                                 comment '更新时间',
  primary key (review_id),
  unique key uk_review_checkin (checkin_id),
  key idx_review_type (type_id)
) engine=innodb auto_increment=100 comment='酒店住客评价表';


-- ============================================================
-- 演示数据
-- ============================================================
insert into hotel_room_type (type_id, type_name, type_code, bed_type, area, max_occupancy, base_price, facilities, description, sort, status, create_by, create_time) values
(100, '标准大床房', 'STD-K', '1', 25.00, 2, 268.00, '免费WiFi,空调,电视,独立卫浴', '约25㎡，1.8米大床，适合情侣或商务出行', 1, '0', 'admin', sysdate()),
(101, '标准双床房', 'STD-T', '2', 28.00, 2, 288.00, '免费WiFi,空调,电视,独立卫浴', '约28㎡，两张1.2米单人床，适合朋友出行', 2, '0', 'admin', sysdate()),
(102, '豪华大床房', 'DLX-K', '1', 35.00, 2, 458.00, '免费WiFi,空调,电视,浴缸,迷你吧', '约35㎡，2米大床，含浴缸与迷你吧', 3, '0', 'admin', sysdate()),
(103, '家庭套房', 'FAM-S', '1', 50.00, 4, 688.00, '免费WiFi,空调,电视,浴缸,厨房,沙发', '约50㎡，一室一厅，可住4人，适合家庭', 4, '0', 'admin', sysdate()),
(104, '商务套房', 'BUS-S', '1', 60.00, 3, 888.00, '免费WiFi,空调,电视,浴缸,办公桌,会客区', '约60㎡，带独立会客区与办公区', 5, '0', 'admin', sysdate());

insert into hotel_room (room_no, floor, type_id, status, create_by, create_time, remark) values
('101', 1, 100, '0', 'admin', sysdate(), null), ('102', 1, 100, '0', 'admin', sysdate(), null),
('103', 1, 100, '0', 'admin', sysdate(), null), ('104', 1, 100, '0', 'admin', sysdate(), null),
('201', 2, 101, '0', 'admin', sysdate(), null), ('202', 2, 101, '0', 'admin', sysdate(), null),
('203', 2, 101, '0', 'admin', sysdate(), null), ('204', 2, 101, '0', 'admin', sysdate(), null),
('301', 3, 102, '0', 'admin', sysdate(), null), ('302', 3, 102, '0', 'admin', sysdate(), null),
('303', 3, 102, '0', 'admin', sysdate(), null),
('401', 4, 103, '0', 'admin', sysdate(), null), ('402', 4, 103, '0', 'admin', sysdate(), null),
('501', 5, 104, '0', 'admin', sysdate(), null), ('502', 5, 104, '0', 'admin', sysdate(), null);

-- 未来 90 天房价日历（按基准价生成）
insert into hotel_price_calendar (type_id, price_date, price, source, create_time)
select t.type_id, date_add(curdate(), interval d.n day), t.base_price, '0', now()
from hotel_room_type t
cross join (
  select a.n + b.n * 10 as n
  from (select 0 n union all select 1 union all select 2 union all select 3 union all select 4
        union all select 5 union all select 6 union all select 7 union all select 8 union all select 9) a
  cross join (select 0 n union all select 1 union all select 2 union all select 3 union all select 4
        union all select 5 union all select 6 union all select 7 union all select 8 union all select 9) b
) d
where d.n < 90;

-- 周五、周六上浮 20%（演示“动态房价”效果，source=1 表示策略价）
update hotel_price_calendar
set price = round(price * 1.2, 2), source = '1'
where dayofweek(price_date) in (6, 7) and source = '0';

-- 示例策略：节假日整段上浮
insert into hotel_price_policy (policy_name, type_id, start_date, end_date, week_days, adjust_type, adjust_value, priority, status, create_by, create_time, remark) values
('周末上浮20%', null, curdate(), date_add(curdate(), interval 365 day), '6,7', '1', 0.20, 10, '0', 'admin', sysdate(), '全部房型周五周六上浮20%'),
('淡季九折', null, curdate(), date_add(curdate(), interval 365 day), '1,2,3,4,5', '1', -0.10, 5, '0', 'admin', sysdate(), '工作日下浮10%');


-- ============================================================
-- 菜单与权限
-- ============================================================
delete from sys_menu where menu_id between 2000 and 2199;

-- 管理端/前台 目录
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark) values
(2000, '酒店管理', 0, 0, 'hotel', null, '', '', 1, 0, 'M', '0', '0', '', 'shopping', 'admin', sysdate(), '酒店管理目录'),

(2010, '房型管理', 2000, 1, 'roomType', 'hotel/roomType/index', '', '', 1, 0, 'C', '0', '0', 'hotel:roomType:list', 'form', 'admin', sysdate(), '房型管理菜单'),
(2011, '房型查询', 2010, 1, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:roomType:query', '#', 'admin', sysdate(), ''),
(2012, '房型新增', 2010, 2, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:roomType:add', '#', 'admin', sysdate(), ''),
(2013, '房型修改', 2010, 3, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:roomType:edit', '#', 'admin', sysdate(), ''),
(2014, '房型删除', 2010, 4, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:roomType:remove', '#', 'admin', sysdate(), ''),

(2020, '房间管理', 2000, 2, 'room', 'hotel/room/index', '', '', 1, 0, 'C', '0', '0', 'hotel:room:list', 'build', 'admin', sysdate(), '房间管理菜单'),
(2021, '房间查询', 2020, 1, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:room:query', '#', 'admin', sysdate(), ''),
(2022, '房间新增', 2020, 2, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:room:add', '#', 'admin', sysdate(), ''),
(2023, '房间修改', 2020, 3, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:room:edit', '#', 'admin', sysdate(), ''),
(2024, '房间删除', 2020, 4, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:room:remove', '#', 'admin', sysdate(), ''),

(2030, '房价日历', 2000, 3, 'price', 'hotel/price/index', '', '', 1, 0, 'C', '0', '0', 'hotel:price:list', 'money', 'admin', sysdate(), '房价日历菜单'),
(2031, '生成房价', 2030, 1, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:price:generate', '#', 'admin', sysdate(), ''),
(2032, '修改房价', 2030, 2, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:price:edit', '#', 'admin', sysdate(), ''),

(2040, '房价策略', 2000, 4, 'pricePolicy', 'hotel/pricePolicy/index', '', '', 1, 0, 'C', '0', '0', 'hotel:pricePolicy:list', 'chart', 'admin', sysdate(), '动态房价策略菜单'),
(2041, '策略查询', 2040, 1, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:pricePolicy:query', '#', 'admin', sysdate(), ''),
(2042, '策略新增', 2040, 2, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:pricePolicy:add', '#', 'admin', sysdate(), ''),
(2043, '策略修改', 2040, 3, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:pricePolicy:edit', '#', 'admin', sysdate(), ''),
(2044, '策略删除', 2040, 4, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:pricePolicy:remove', '#', 'admin', sysdate(), ''),

(2050, '订单管理', 2000, 5, 'order', 'hotel/order/index', '', '', 1, 0, 'C', '0', '0', 'hotel:order:list', 'list', 'admin', sysdate(), '订单管理菜单'),
(2051, '订单详情', 2050, 1, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:order:query', '#', 'admin', sysdate(), ''),
(2052, '取消订单', 2050, 2, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:order:cancel', '#', 'admin', sysdate(), ''),
(2053, '订单退款', 2050, 3, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:order:refund', '#', 'admin', sysdate(), ''),

(2060, '入住管理', 2000, 6, 'checkin', 'hotel/checkin/index', '', '', 1, 0, 'C', '0', '0', 'hotel:checkin:list', 'people', 'admin', sysdate(), '入住管理菜单'),
(2061, '入住登记', 2060, 1, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:checkin:add', '#', 'admin', sysdate(), ''),
(2062, '换房', 2060, 2, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:checkin:change', '#', 'admin', sysdate(), ''),
(2063, '续住', 2060, 3, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:checkin:extend', '#', 'admin', sysdate(), ''),
(2064, '退房结账', 2060, 4, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:checkin:checkout', '#', 'admin', sysdate(), ''),

(2070, '房态图', 2000, 7, 'roomStatus', 'hotel/roomStatus/index', '', '', 1, 0, 'C', '0', '0', 'hotel:room:status', 'grid', 'admin', sysdate(), '前台房态图菜单'),

(2080, '报表统计', 2000, 8, 'report', 'hotel/report/index', '', '', 1, 0, 'C', '0', '0', 'hotel:report:view', 'chart', 'admin', sysdate(), '营收/入住率报表菜单'),

(2090, '住客管理', 2000, 9, 'guest', 'hotel/guest/index', '', '', 1, 0, 'C', '0', '0', 'hotel:guest:list', 'peoples', 'admin', sysdate(), '住客档案菜单'),
(2091, '住客查询', 2090, 1, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:guest:query', '#', 'admin', sysdate(), ''),
(2092, '住客修改', 2090, 2, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:guest:edit', '#', 'admin', sysdate(), ''),

(2095, '评价管理', 2000, 10, 'review', 'hotel/review/index', '', '', 1, 0, 'C', '0', '0', 'hotel:review:list', 'message', 'admin', sysdate(), '住客评分与匿名评论（只读）'),
(2096, '评价查询', 2095, 1, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:review:query', '#', 'admin', sysdate(), ''),
(2097, '评价回复', 2095, 2, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:review:reply', '#', 'admin', sysdate(), '管理员回复住客评价'),

-- 住客端菜单
(2100, '酒店服务', 0, 5, 'hotelService', null, '', '', 1, 0, 'M', '0', '0', '', 'guide', 'admin', sysdate(), '住客端目录'),
(2110, '房型预订', 2100, 1, 'booking', 'hotel/booking/index', '', '', 1, 0, 'C', '0', '0', 'hotel:booking:view', 'shopping', 'admin', sysdate(), '住客查询房型与房价'),
(2120, '我的订单', 2100, 2, 'myOrder', 'hotel/myOrder/index', '', '', 1, 0, 'C', '0', '0', 'hotel:order:my', 'list', 'admin', sysdate(), '住客订单列表'),
(2130, '个人中心', 2100, 3, 'profile', 'hotel/profile/index', '', '', 1, 0, 'C', '0', '0', 'hotel:guest:profile', 'user', 'admin', sysdate(), '住客个人信息与入住记录'),
(2140, '酒店评论区', 2100, 4, 'reviews', 'hotel/reviews/index', '', '', 1, 0, 'C', '0', '0', 'hotel:review:public', 'message', 'admin', sysdate(), '住客浏览其他住客的匿名评价与酒店回复');


-- ============================================================
-- 角色：住客 / 前台 / 酒店管理员
-- ============================================================
delete from sys_role where role_id in (9001, 9002, 9003);
insert into sys_role (role_id, role_name, role_key, role_sort, data_scope, menu_check_strictly, dept_check_strictly, status, del_flag, create_by, create_time, remark) values
(9001, '住客',       'guest',      10, '1', 1, 1, '0', '0', 'admin', sysdate(), '酒店住客角色'),
(9002, '前台员工',   'reception',  11, '1', 1, 1, '0', '0', 'admin', sysdate(), '酒店前台角色'),
(9003, '酒店管理员', 'hotel_admin', 12, '1', 1, 1, '0', '0', 'admin', sysdate(), '酒店管理员角色');

delete from sys_role_menu where role_id in (9001, 9002, 9003);

-- 住客：酒店服务目录 + 房型预订/我的订单/个人中心
insert into sys_role_menu (role_id, menu_id) values
(9001, 2100), (9001, 2110), (9001, 2120), (9001, 2130), (9001, 2140);

-- 前台：房态图、入住管理、订单管理、住客管理（含按钮）
insert into sys_role_menu (role_id, menu_id) values
(9002, 2000), (9002, 2070),
(9002, 2060), (9002, 2061), (9002, 2062), (9002, 2063), (9002, 2064),
(9002, 2050), (9002, 2051), (9002, 2052),
(9002, 2090), (9002, 2091), (9002, 2092);

-- 酒店管理员：酒店管理下的全部菜单（评价管理只读，不含删除按钮）
insert into sys_role_menu (role_id, menu_id)
select 9003, menu_id from sys_menu where menu_id between 2000 and 2097;


-- ============================================================
-- 演示账号（密码均为 admin123）
-- ============================================================
delete from sys_user_role where user_id in (9001, 9002, 9003);
delete from sys_user where user_id in (9001, 9002, 9003);
insert into sys_user (user_id, dept_id, user_name, nick_name, user_type, email, phonenumber, sex, avatar, password, status, del_flag, login_ip, login_date, pwd_update_date, create_by, create_time, remark) values
(9001, 103, 'guest01',   '测试住客', '01', 'guest@qq.com',     '13800000001', '0', '', '$2a$10$7JB720yubVSZvUI0rEqK/.VqGOZTH.ulu33dHOiBE8ByOhJIrdAu2', '0', '0', '', null, sysdate(), 'admin', sysdate(), '演示住客'),
(9002, 103, 'reception', '前台小王', '02', 'reception@qq.com', '13800000002', '0', '', '$2a$10$7JB720yubVSZvUI0rEqK/.VqGOZTH.ulu33dHOiBE8ByOhJIrdAu2', '0', '0', '', null, sysdate(), 'admin', sysdate(), '演示前台'),
(9003, 103, 'hoteladmin','酒店管理员','03', 'hotel@qq.com',     '13800000003', '0', '', '$2a$10$7JB720yubVSZvUI0rEqK/.VqGOZTH.ulu33dHOiBE8ByOhJIrdAu2', '0', '0', '', null, sysdate(), 'admin', sysdate(), '演示酒店管理员');

insert into sys_user_role (user_id, role_id) values (9001, 9001), (9002, 9002), (9003, 9003);

delete from hotel_guest where guest_id = 9001;
insert into hotel_guest (guest_id, user_id, real_name, phone, gender, member_level, create_by, create_time) values
(9001, 9001, '张三', '13800000001', '0', 'normal', 'admin', sysdate());


-- ============================================================
-- 字典与参数
-- ============================================================
delete from sys_dict_data where dict_type in ('hotel_room_status', 'hotel_order_status', 'hotel_pay_status', 'hotel_bed_type', 'hotel_change_type', 'hotel_user_type');
delete from sys_dict_type where dict_type in ('hotel_room_status', 'hotel_order_status', 'hotel_pay_status', 'hotel_bed_type', 'hotel_change_type', 'hotel_user_type');

insert into sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark) values
('酒店房态', 'hotel_room_status', '0', 'admin', sysdate(), '房间状态'),
('酒店订单状态', 'hotel_order_status', '0', 'admin', sysdate(), '订单状态'),
('酒店支付状态', 'hotel_pay_status', '0', 'admin', sysdate(), '支付状态'),
('酒店床型', 'hotel_bed_type', '0', 'admin', sysdate(), '床型'),
('酒店变更类型', 'hotel_change_type', '0', 'admin', sysdate(), '换房/续住'),
('用户身份', 'hotel_user_type', '0', 'admin', sysdate(), '账号身份（住客/前台/管理员）');

insert into sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time) values
(1, '空闲',   '0', 'hotel_room_status', '', 'success', 'Y', '0', 'admin', sysdate()),
(2, '已预订', '1', 'hotel_room_status', '', 'info',    'N', '0', 'admin', sysdate()),
(3, '在住',   '2', 'hotel_room_status', '', 'primary', 'N', '0', 'admin', sysdate()),
(4, '维修',   '3', 'hotel_room_status', '', 'danger',  'N', '0', 'admin', sysdate()),
(5, '待清扫', '4', 'hotel_room_status', '', 'warning', 'N', '0', 'admin', sysdate()),

(1, '待支付', '0', 'hotel_order_status', '', 'warning', 'N', '0', 'admin', sysdate()),
(2, '待入住', '1', 'hotel_order_status', '', 'info',    'N', '0', 'admin', sysdate()),
(3, '已入住', '2', 'hotel_order_status', '', 'primary', 'N', '0', 'admin', sysdate()),
(4, '已退房', '3', 'hotel_order_status', '', 'success', 'N', '0', 'admin', sysdate()),
(5, '已取消', '4', 'hotel_order_status', '', 'danger',  'N', '0', 'admin', sysdate()),
(6, '已超时', '5', 'hotel_order_status', '', 'info',    'N', '0', 'admin', sysdate()),

(1, '待支付', '0', 'hotel_pay_status', '', 'warning', 'N', '0', 'admin', sysdate()),
(2, '已支付', '1', 'hotel_pay_status', '', 'success', 'N', '0', 'admin', sysdate()),
(3, '已退款', '2', 'hotel_pay_status', '', 'danger',  'N', '0', 'admin', sysdate()),

(1, '大床',   '1', 'hotel_bed_type', '', '', 'N', '0', 'admin', sysdate()),
(2, '双床',   '2', 'hotel_bed_type', '', '', 'N', '0', 'admin', sysdate()),
(3, '上下铺', '3', 'hotel_bed_type', '', '', 'N', '0', 'admin', sysdate()),

(1, '换房', '1', 'hotel_change_type', '', 'primary', 'N', '0', 'admin', sysdate()),
(2, '续住', '2', 'hotel_change_type', '', 'success', 'N', '0', 'admin', sysdate()),

(1, '系统用户',   '00', 'hotel_user_type', '', 'info',    'N', '0', 'admin', sysdate()),
(2, '住客',       '01', 'hotel_user_type', '', 'warning', 'N', '0', 'admin', sysdate()),
(3, '前台员工',   '02', 'hotel_user_type', '', 'primary', 'N', '0', 'admin', sysdate()),
(4, '酒店管理员', '03', 'hotel_user_type', '', 'success', 'N', '0', 'admin', sysdate());

-- 开启自助注册（若依默认关闭）
update sys_config set config_value = 'true' where config_key = 'sys.account.registerUser';


-- ============================================================
-- 账号身份标记（sys_user.user_type）
--   00 系统用户 / 01 住客 / 02 前台员工 / 03 酒店管理员
-- 登录身份由角色决定，user_type 仅用于用户管理界面的区分与筛选；
-- 以下语句按角色补全已有账号的类型，可重复执行（新机器导入时也会执行）。
-- ============================================================
update sys_user set user_type = '01'
where user_id in (select user_id from sys_user_role where role_id = 9001);
update sys_user set user_type = '02'
where user_id in (select user_id from sys_user_role where role_id = 9002);
update sys_user set user_type = '03'
where user_id in (select user_id from sys_user_role where role_id = 9003);
