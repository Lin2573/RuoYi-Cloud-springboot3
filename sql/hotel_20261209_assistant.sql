-- ============================================================
-- 酒店智能助手：菜单与权限
-- 适用：RuoYi-Cloud 酒店管理系统
-- 说明：三个角色共用一套接口 /hotel/assistant/*，后端按登录角色决定
--       系统提示词、可用工具集与数据范围，因此只需两个菜单入口：
--       住客端目录(2100) 下一个，酒店管理目录(2000) 下一个。
-- 可重复执行。
-- ============================================================

-- ----------------------------
-- 1、菜单
-- ----------------------------
delete from sys_menu where menu_id in (2155, 2156);

insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark) values
(2155, '智能助手', 2100, 5, 'assistant', 'hotel/assistant/index', '', 'GuestAssistant', 1, 0, 'C', '0', '0', 'hotel:assistant:chat', 'message', 'admin', sysdate(), '住客智能助手：房态房价、房型推荐、我的订单、政策问答'),
(2156, '智能助手', 2000, 16, 'assistant', 'hotel/assistant/index', '', 'StaffAssistant', 1, 0, 'C', '0', '0', 'hotel:assistant:chat', 'message', 'admin', sysdate(), '前台/管理员智能助手：房态总览、待入住订单、调价策略');

-- ----------------------------
-- 2、角色授权
-- ----------------------------
delete from sys_role_menu where menu_id in (2155, 2156);

-- 住客：住客端入口
insert into sys_role_menu (role_id, menu_id) values (9001, 2155);

-- 前台：员工端入口
insert into sys_role_menu (role_id, menu_id) values (9002, 2156);

-- 酒店管理员：员工端入口（9003 原授权区间为 2000~2097，此处必须显式补上）
insert into sys_role_menu (role_id, menu_id) values (9003, 2156);

-- ============================================================
-- 执行后请让已登录账号退出并重新登录一次（刷新菜单与权限缓存）。
-- 若前端侧边栏仍看不到入口，检查「系统管理-角色管理」中对应角色是否勾选了新菜单。
-- ============================================================