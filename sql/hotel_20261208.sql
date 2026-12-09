-- ============================================================
-- 酒店模块增量脚本 2026-12-08（执行库：ry-cloud）
--
-- 用途：为住客/前台/管理员智能助手补全后端能力与权限。
-- 说明：**不要重跑 hotel_20261118.sql**（会清空业务数据），
--       只执行本文件即可。脚本可重复执行（幂等）。
--
-- 本文件内容：
--   1) 新增 hotel_faq 政策问答表 + 演示知识库素材（住客助手 RAG 用）
--   2) 新增权限 hotel:stayRequest:list（前台查看续住/退房申请）
--   3) 新增权限 hotel:faq:query / add / edit / remove（管理员维护政策问答）
--   4) 角色授权：前台 9002、酒店管理员 9003
--
-- 不涉及数据库结构变更的部分（在代码里改）：
--   - GET /hotel/roomType/availability 房型可售查询
--   - GET /hotel/checkin/precheck/{orderId} 入住预检
--   - GET /hotel/stayRequest/list 续住退房申请列表
--   - GET /hotel/report/summary 补充 hotel:report:view 权限（住客不再能看营收）
-- ============================================================

SET NAMES utf8mb4;

-- ----------------------------
-- 1、政策问答表（住客助手知识库）
-- ----------------------------
create table if not exists hotel_faq (
  faq_id      bigint(20)    not null auto_increment    comment '问答ID',
  category    varchar(32)   default 'policy'           comment '分类（checkin入住退房 service服务设施 policy政策规则 payment支付发票）',
  question    varchar(200)  not null                   comment '标准问题',
  answer      varchar(2000) not null                   comment '标准答案',
  keywords    varchar(500)  default ''                 comment '检索关键词（逗号分隔）',
  sort        int(4)        default 0                  comment '排序',
  status      char(1)       default '0'                comment '状态（0上架 1下架）',
  del_flag    char(1)       default '0'                comment '删除标志（0存在 2删除）',
  create_by   varchar(64)   default ''                 comment '创建者',
  create_time datetime                                 comment '创建时间',
  update_by   varchar(64)   default ''                 comment '更新者',
  update_time datetime                                 comment '更新时间',
  remark      varchar(500)  default null               comment '备注',
  primary key (faq_id),
  key idx_faq_category (category),
  key idx_faq_status (status)
) engine=innodb auto_increment=1001 comment='酒店政策问答表';

-- 演示素材：以下内容为示例，请按酒店实际政策在后台或本表中修改
insert ignore into hotel_faq (faq_id, category, question, answer, keywords, sort, status, create_by, create_time, remark) values
(1001, 'checkin', '入住和退房时间是几点？',
 '入住时间为入住当日 14:00 之后，退房时间为离店当日 12:00 之前。如提前到店且房间已准备好，可提前办理入住；房间尚未清扫完成时，可先在前台寄存行李。',
 '入住时间,几点入住,退房时间,几点退房,check in,check out,办理入住', 1, '0', 'admin', sysdate(), '示例内容'),
(1002, 'checkin', '可以提前入住或延迟退房吗？',
 '可以视当日房态申请。提前入住最早可至 10:00，延迟退房最晚可至 14:00；超出 14:00 按半天房费计收，超出 18:00 按全天房费计收。建议提前联系前台确认房态。',
 '提前入住,延迟退房,晚点退房,加半天,超时退房', 2, '0', 'admin', sysdate(), '示例内容'),
(1003, 'service', '早餐几点开始？房费含早餐吗？',
 '早餐时间为每日 07:00-10:00，地点在一楼餐厅。房费是否含早以所订房型说明为准：标准房型不含早，可在前台加购（成人 48 元/位，儿童 1.2 米以下免费）。',
 '早餐,早饭,含早,含早餐,早餐时间,早餐价格', 3, '0', 'admin', sysdate(), '示例内容'),
(1004, 'service', '有免费 WiFi 吗？',
 '有。全酒店覆盖免费 WiFi，客房内网络名称与密码见房卡套或电视开机页，公共区域可直接连接。',
 'wifi,无线网,网络,上网,密码', 4, '0', 'admin', sysdate(), '示例内容'),
(1005, 'service', '停车怎么收费？',
 '住店客人可免费停车，车位有限先到先得。入场时请在闸机处登记车牌，退房时到前台核销停车券。',
 '停车,车位,停车场,免费停车,停车费', 5, '0', 'admin', sysdate(), '示例内容'),
(1006, 'policy', '入住需要交押金吗？',
 '需要。办理入住时按房型收取押金：标准房型 300 元/间，套房 800 元/间。押金支持现金、微信、支付宝及银行卡预授权，退房结账后原路退回。',
 '押金,预付,保证金,押金多少', 6, '0', 'admin', sysdate(), '示例内容'),
(1007, 'policy', '可以加床吗？怎么收费？',
 '大床房可加一张折叠床，收费 120 元/晚（含一份早餐）。受消防与房间面积限制，双床房及部分房型不支持加床，请以房型说明为准。',
 '加床,多一个人,第三人,床位,加人', 7, '0', 'admin', sysdate(), '示例内容'),
(1008, 'policy', '可以带宠物入住吗？',
 '抱歉，除持证导盲犬外，酒店暂不接待宠物入住。如需寄养，前台可协助联系附近宠物店。',
 '宠物,狗,猫,带宠物,寄养', 8, '0', 'admin', sysdate(), '示例内容'),
(1009, 'policy', '儿童入住有什么规定？',
 '1.2 米以下儿童随成人入住不占床免费，早餐免费；1.2-1.5 米儿童早餐半价；占床儿童按成人标准计费。每间房最多 2 名成人携带 2 名儿童。',
 '儿童,小孩,孩子,婴儿,加婴儿床', 9, '0', 'admin', sysdate(), '示例内容'),
(1010, 'policy', '订单可以取消或退款吗？',
 '入住前 24 小时以上取消，全额退款；入住前 24 小时内取消，收取首晚房费；已入住或已过入住日期的订单不可取消。退款一般在 1-3 个工作日原路退回。',
 '取消,退订,退款,退钱,改期,取消订单', 10, '0', 'admin', sysdate(), '示例内容'),
(1011, 'policy', '可以开发票吗？',
 '可以。退房时向前台提供开票信息（单位名称、税号）即可开具增值税普通发票或专用发票，支持电子发票发送至邮箱。',
 '发票,开票,报销,税号,电子发票,增值税', 11, '0', 'admin', sysdate(), '示例内容'),
(1012, 'checkin', '在住期间怎么申请续住？',
 '打开「个人中心 → 我的入住记录」，选择「申请续住」并选择新的退房日期，系统按当前房价日历计算续住房费，支付成功后自动延长入住并更新订单。也可直接联系前台办理。',
 '续住,延长,多住一晚,延住,续房', 12, '0', 'admin', sysdate(), '示例内容'),
(1013, 'checkin', '怎么办理退房？',
 '两种方式：一是到前台办理退房结账，交还房卡并核对消费；二是在「个人中心 → 我的入住记录」中自助申请退房，房间转为待清扫、订单转为已退房。退房后可对本次入住评分。',
 '退房,结账,离店,退房流程,怎么退房', 13, '0', 'admin', sysdate(), '示例内容'),
(1014, 'service', '酒店有哪些配套设施？',
 '酒店提供免费 WiFi、24 小时热水、空调、行李寄存、叫醒服务与自助洗衣房。健身房开放时间 06:00-23:00，会议室需提前一天预订。',
 '设施,健身房,洗衣,行李寄存,叫醒,会议室,配套', 14, '0', 'admin', sysdate(), '示例内容');

-- ----------------------------
-- 2、新增权限菜单
-- ----------------------------
delete from sys_menu where menu_id in (2065, 2150, 2151, 2152, 2153);

insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark) values
(2065, '续住退房申请', 2060, 5, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:stayRequest:list', '#', 'admin', sysdate(), '前台查看住客提交的续住/退房申请'),
(2150, '政策问答查询', 2000, 11, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:faq:query', '#', 'admin', sysdate(), '住客助手知识库维护'),
(2151, '政策问答新增', 2000, 12, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:faq:add', '#', 'admin', sysdate(), ''),
(2152, '政策问答修改', 2000, 13, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:faq:edit', '#', 'admin', sysdate(), ''),
(2153, '政策问答删除', 2000, 14, '', null, '', '', 1, 0, 'F', '0', '0', 'hotel:faq:remove', '#', 'admin', sysdate(), '');

-- ----------------------------
-- 3、角色授权
-- ----------------------------
delete from sys_role_menu where menu_id in (2065, 2150, 2151, 2152, 2153);

-- 前台：续住/退房申请
insert into sys_role_menu (role_id, menu_id) values (9002, 2065);

-- 酒店管理员：续住/退房申请 + 政策问答维护
insert into sys_role_menu (role_id, menu_id) values
(9003, 2065), (9003, 2150), (9003, 2151), (9003, 2152), (9003, 2153);

-- ============================================================
-- 执行后请重启 ruoyi-system（Mapper XML 在启动时解析），
-- 并让已登录账号重新登录一次（刷新权限缓存）。
-- ============================================================