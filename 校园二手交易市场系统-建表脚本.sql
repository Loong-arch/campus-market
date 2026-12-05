-- ============================================================
-- 校园二手交易市场系统 - 数据库建表脚本
-- 数据库：MySQL 8.x，字符集 utf8mb4，存储引擎 InnoDB
-- 说明：共 25 张表，覆盖普通用户/商家/管理员/商品/商品图片/购物车/
--       订单/订单明细/托管资金账户/用户钱包/钱包流水/积分记录/
--       商品评价/商家对买家评价/退货申请、商家等级费率与门槛表、商家等级评估表、
--       手续费与等级评估配置表、模拟充值订单表、商品议价报价表、首页轮播图表、
--       商家处罚记录表、买家黑名单表与订单交易约定表。
-- ============================================================

CREATE DATABASE db_2024011362 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE db_2024011362;

SET NAMES utf8mb4;

-- 1. 普通用户表
CREATE TABLE user (
  id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  username        VARCHAR(50)  NOT NULL COMMENT '登录账号',
  password        VARCHAR(100) NOT NULL COMMENT '密码(BCrypt加密)',
  name            VARCHAR(50)  NOT NULL COMMENT '姓名',
  phone           VARCHAR(20)  NOT NULL COMMENT '手机号',
  email           VARCHAR(100) DEFAULT NULL COMMENT '邮箱',
  city            VARCHAR(50)  DEFAULT NULL COMMENT '城市',
  gender          TINYINT      NOT NULL DEFAULT 0 COMMENT '性别:0未知,1男,2女',
  bank_account    CHAR(16)     DEFAULT NULL COMMENT '银行账号(16位数字)',
  status          TINYINT      NOT NULL DEFAULT 0 COMMENT '注册状态:0待审核,1审核通过,2拒绝,3封禁',
  status_before_ban TINYINT    DEFAULT NULL COMMENT '封禁前的注册状态(解封时恢复)',
  avatar          VARCHAR(255) DEFAULT NULL COMMENT '头像URL',
  buyer_good_rate DECIMAL(5,2) NOT NULL DEFAULT 100.00 COMMENT '买家商家好评率(%)',
  create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted         TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除:0否,1是',
  delete_time     DATETIME     DEFAULT NULL COMMENT '注销时间',
  delete_operator BIGINT UNSIGNED DEFAULT NULL COMMENT '注销操作人(管理员ID)',
  delete_reason   VARCHAR(255) DEFAULT NULL COMMENT '注销原因',
  PRIMARY KEY (id),
  UNIQUE KEY uk_username (username),
  UNIQUE KEY uk_phone (phone),
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='普通用户表';

-- 2. 商家表
CREATE TABLE merchant (
  id                   BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  username             VARCHAR(50)  NOT NULL COMMENT '登录账号',
  password             VARCHAR(100) NOT NULL COMMENT '密码(BCrypt加密)',
  name                 VARCHAR(50)  NOT NULL COMMENT '姓名',
  phone                VARCHAR(20)  NOT NULL COMMENT '手机号',
  gender               TINYINT      NOT NULL DEFAULT 0 COMMENT '性别:0未知,1男,2女',
  bank_account         CHAR(16)     NOT NULL COMMENT '银行账号(16位数字)',
  shop_name            VARCHAR(100) NOT NULL COMMENT '店铺名称',
  business_license_url VARCHAR(255) NOT NULL COMMENT '营业执照图片URL',
  id_card_url          VARCHAR(255) NOT NULL COMMENT '身份证图片URL',
  level                TINYINT      NOT NULL DEFAULT 1 COMMENT '商家等级1-5(越高费率越高)',
  level_source         TINYINT      NOT NULL DEFAULT 0 COMMENT '等级来源:0手动,1自动',
  level_update_time    DATETIME     DEFAULT NULL COMMENT '最近一次等级变更时间(升级后60天降级保护)',
  level_lock_until     DATETIME     DEFAULT NULL COMMENT '人工调整保护截止(90天内不自动评估)',
  level_fail_streak    INT          NOT NULL DEFAULT 0 COMMENT '连续未达标次数(连续2次才降级)',
  status               TINYINT      NOT NULL DEFAULT 0 COMMENT '注册状态:0待审核,1审核通过,2拒绝,3封禁',
  ban_until            DATETIME     DEFAULT NULL COMMENT '限时封禁截止时间(读取时判断,空=未封禁)',
  shop_closed          TINYINT      NOT NULL DEFAULT 0 COMMENT '店铺关停:0正常,1暂停营业(前台不可见,仅可处理订单退货)',
  create_time          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted              TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除:0否,1是',
  PRIMARY KEY (id),
  UNIQUE KEY uk_username (username),
  UNIQUE KEY uk_phone (phone),
  KEY idx_level (level),
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商家表';

-- 3. 管理员表
CREATE TABLE admin (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  username    VARCHAR(50)  NOT NULL COMMENT '登录账号',
  password    VARCHAR(100) NOT NULL COMMENT '密码(BCrypt加密)',
  name        VARCHAR(50)  NOT NULL COMMENT '姓名',
  phone       VARCHAR(20)  DEFAULT NULL COMMENT '手机号',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='管理员表';

-- 初始管理员账号（空库冷启动必需：用户/商家注册后须管理员审核才能登录）
-- 账号：admin    密码：Admin@123（库中存 BCrypt 密文，与 AuthServiceImpl.loginAdmin 的 BCrypt.checkpw 匹配）
-- 首次登录后请立即修改密码
INSERT INTO admin (username, password, name, phone) VALUES
  ('admin', '$2a$10$7olyBgdYRRhg2/tSBi4ClOhmJpwjcSrVJwmG6LXrE6naLjZqulP.m', '系统管理员', '13800000000');

-- 4. 商家等级费率与门槛表（等级越高费率越高、门槛越高）
-- 月度评估取"全部门槛都满足"的最高等级；L1 为兜底
CREATE TABLE merchant_level (
  level            TINYINT      NOT NULL COMMENT '商家等级1-5',
  fee_rate         DECIMAL(5,4) NOT NULL COMMENT '交易手续费率(等级越高费率越高)',
  min_gmv          DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '近90天成交额门槛(元)',
  min_satisfaction DECIMAL(3,2) NOT NULL DEFAULT 0 COMMENT '最低满意度门槛',
  min_orders       INT          NOT NULL DEFAULT 0 COMMENT '最少已结算明细数',
  max_return_rate  DECIMAL(5,2) NOT NULL DEFAULT 100.00 COMMENT '退货率上限(%)',
  remark           VARCHAR(50)  DEFAULT NULL COMMENT '等级定位/备注',
  PRIMARY KEY (level)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商家等级费率与门槛表';

INSERT INTO merchant_level
  (level, fee_rate, min_gmv, min_satisfaction, min_orders, max_return_rate, remark) VALUES
  (1, 0.0010,    0.00, 0.00,  0, 100.00, '起步/观察'),
  (2, 0.0020,   50.00, 4.00,  1, 100.00, '成长'),
  (3, 0.0050,  200.00, 4.20,  3,  20.00, '良好'),
  (4, 0.0075,  400.00, 4.50,  5,  10.00, '优质'),
  (5, 0.0100, 2000.00, 4.70, 20,   5.00, '金牌');

-- 5. 商品表
CREATE TABLE product (
  id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  merchant_id     BIGINT UNSIGNED NOT NULL COMMENT '商家ID',
  name            VARCHAR(100) NOT NULL COMMENT '商品名称',
  category        VARCHAR(50)  NOT NULL COMMENT '商品类别',
  original_price  DECIMAL(10,2) NOT NULL COMMENT '原价',
  discount_price  DECIMAL(10,2) NOT NULL COMMENT '折扣价(成交价)',
  size            VARCHAR(100) DEFAULT NULL COMMENT '尺寸',
  description     TEXT COMMENT '使用说明',
  allow_bargain   TINYINT      NOT NULL DEFAULT 0 COMMENT '是否允许议价:0否,1是',
  stock           INT          NOT NULL DEFAULT 0 COMMENT '商品数量/库存',
  condition_level TINYINT      NOT NULL DEFAULT 1 COMMENT '新旧程度:1全新,2九成新,3八成新,4七成新,5六成新及以下',
  status          TINYINT      NOT NULL DEFAULT 0 COMMENT '状态:0创建,1待审核,2已发布,3锁定,4已售出,5已下架',
  sales_count     INT          NOT NULL DEFAULT 0 COMMENT '历史销量',
  good_rate       DECIMAL(5,2) NOT NULL DEFAULT 100.00 COMMENT '好评率(%)',
  create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted         TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除:0否,1是',
  PRIMARY KEY (id),
  KEY idx_merchant (merchant_id),
  KEY idx_status (status),
  KEY idx_name (name),
  KEY idx_sort (discount_price, sales_count, good_rate),
  CONSTRAINT fk_product_merchant FOREIGN KEY (merchant_id) REFERENCES merchant (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品表';

-- 6. 商品图片表
CREATE TABLE product_image (
  id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  product_id BIGINT UNSIGNED NOT NULL COMMENT '商品ID',
  image_url  VARCHAR(255) NOT NULL COMMENT '图片URL',
  sort_order INT NOT NULL DEFAULT 0 COMMENT '排序',
  PRIMARY KEY (id),
  KEY idx_product (product_id),
  CONSTRAINT fk_image_product FOREIGN KEY (product_id) REFERENCES product (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品图片表(一对多关联商品)';

-- 7. 购物车表
CREATE TABLE cart_item (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  user_id     BIGINT UNSIGNED NOT NULL COMMENT '买家用户ID',
  product_id  BIGINT UNSIGNED NOT NULL COMMENT '商品ID',
  quantity    INT NOT NULL DEFAULT 1 COMMENT '数量',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_product (user_id, product_id),
  CONSTRAINT fk_cart_user FOREIGN KEY (user_id) REFERENCES user (id),
  CONSTRAINT fk_cart_product FOREIGN KEY (product_id) REFERENCES product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='购物车表';

-- 8. 订单表
CREATE TABLE orders (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  order_no      VARCHAR(32)  NOT NULL COMMENT '订单号(唯一)',
  user_id       BIGINT UNSIGNED NOT NULL COMMENT '买家用户ID',
  total_amount  DECIMAL(12,2) NOT NULL COMMENT '商品总额',
  points_deduct DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '积分抵扣金额',
  actual_amount DECIMAL(12,2) NOT NULL COMMENT '实付金额(总-抵扣)',
  status        TINYINT NOT NULL DEFAULT 0 COMMENT '0待付款,1已付款待发货,2已发货待收货,3已完成,4已取消,5部分退款,6已退款',
  order_time    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '下单时间(用于计算7天自动确认)',
  confirm_time  DATETIME DEFAULT NULL COMMENT '确认收货时间(用于24小时退货窗口)',
  create_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_order_no (order_no),
  KEY idx_user (user_id),
  KEY idx_status (status),
  CONSTRAINT fk_order_user FOREIGN KEY (user_id) REFERENCES user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单表';

-- 9. 订单明细表
CREATE TABLE order_item (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  order_id      BIGINT UNSIGNED NOT NULL COMMENT '订单ID',
  merchant_id   BIGINT UNSIGNED NOT NULL COMMENT '商家ID',
  product_id    BIGINT UNSIGNED NOT NULL COMMENT '商品ID',
  product_name  VARCHAR(100) NOT NULL COMMENT '商品名称快照',
  product_image VARCHAR(255) DEFAULT NULL COMMENT '商品图片快照',
  price         DECIMAL(10,2) NOT NULL COMMENT '成交单价',
  quantity      INT NOT NULL COMMENT '数量',
  subtotal      DECIMAL(12,2) NOT NULL COMMENT '小计',
  status        TINYINT NOT NULL DEFAULT 0 COMMENT '0待发货,1已发货,2待收货,3已完成,4退款中,5已退款',
  ship_time     DATETIME DEFAULT NULL COMMENT '商家发货时间(自动确认收货时间基准)',
  ship_remark   VARCHAR(255) DEFAULT NULL COMMENT '发货备注',
  create_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_order (order_id),
  KEY idx_merchant (merchant_id),
  KEY idx_status (status),
  CONSTRAINT fk_item_order FOREIGN KEY (order_id) REFERENCES orders (id),
  CONSTRAINT fk_item_merchant FOREIGN KEY (merchant_id) REFERENCES merchant (id),
  CONSTRAINT fk_item_product FOREIGN KEY (product_id) REFERENCES product (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单明细表(跨商家按明细结算)';

-- 10. 托管资金账户表
CREATE TABLE escrow_account (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  order_item_id BIGINT UNSIGNED NOT NULL COMMENT '订单明细ID(唯一)',
  order_id      BIGINT UNSIGNED NOT NULL COMMENT '订单ID',
  merchant_id   BIGINT UNSIGNED NOT NULL COMMENT '收款商家ID',
  buyer_id      BIGINT UNSIGNED NOT NULL COMMENT '付款买家用户ID',
  amount        DECIMAL(12,2) NOT NULL COMMENT '托管金额',
  fee_rate      DECIMAL(5,4) NOT NULL DEFAULT 0 COMMENT '结算费率快照',
  fee_amount    DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '手续费金额',
  settle_amount DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '结算给商家金额',
  status        TINYINT NOT NULL DEFAULT 0 COMMENT '托管状态:0托管中,1已结算,2已退款',
  create_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '入托管时间',
  settle_time   DATETIME DEFAULT NULL COMMENT '结算时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_order_item (order_item_id),
  KEY idx_order (order_id),
  KEY idx_merchant (merchant_id),
  KEY idx_status (status),
  CONSTRAINT fk_escrow_item FOREIGN KEY (order_item_id) REFERENCES order_item (id),
  CONSTRAINT fk_escrow_order FOREIGN KEY (order_id) REFERENCES orders (id),
  CONSTRAINT fk_escrow_merchant FOREIGN KEY (merchant_id) REFERENCES merchant (id),
  CONSTRAINT fk_escrow_buyer FOREIGN KEY (buyer_id) REFERENCES user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='托管资金账户表(下单资金先入托管,结算扣手续费转商家)';

-- 11. 用户钱包表（普通用户/商家/平台统一钱包）
CREATE TABLE wallet (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  owner_type  TINYINT NOT NULL DEFAULT 0 COMMENT '账户类型:0普通用户,1商家,2平台',
  owner_id    BIGINT UNSIGNED NOT NULL COMMENT '账户ID(用户或商家ID;平台钱包固定为0)',
  balance     DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '余额(元)',
  points      INT NOT NULL DEFAULT 0 COMMENT '积分余额',
  version     INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_owner (owner_type, owner_id),
  KEY idx_owner_type (owner_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户钱包表(普通用户、商家、平台统一钱包)';

-- 平台虚拟钱包：归集交易手续费，owner_type=2, owner_id=0
-- 代码在首次写入时也会按需开户；(owner_type, owner_id) 唯一索引 uk_owner 防并发重复开户
INSERT IGNORE INTO wallet (owner_type, owner_id, balance, points) VALUES (2, 0, 0.00, 0);

-- 12. 钱包收支流水表
CREATE TABLE wallet_record (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  wallet_id     BIGINT UNSIGNED NOT NULL COMMENT '钱包ID',
  type          TINYINT NOT NULL COMMENT '收支类型:1充值,2消费,3收入,4退款,5手续费',
  amount        DECIMAL(12,2) NOT NULL COMMENT '变动金额(正入负出)',
  balance_after DECIMAL(12,2) NOT NULL COMMENT '变动后余额',
  order_id      BIGINT UNSIGNED DEFAULT NULL COMMENT '关联订单ID',
  remark        VARCHAR(255) DEFAULT NULL COMMENT '备注',
  create_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_wallet (wallet_id),
  KEY idx_order (order_id),
  KEY idx_type (type),
  CONSTRAINT fk_wrecord_wallet FOREIGN KEY (wallet_id) REFERENCES wallet (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='钱包收支流水表(记录每一笔收支)';

-- 13. 积分记录表
CREATE TABLE points_record (
  id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  wallet_id    BIGINT UNSIGNED NOT NULL COMMENT '钱包ID',
  type         TINYINT NOT NULL COMMENT '积分类型:1获取,2抵扣',
  points       INT NOT NULL COMMENT '变动积分(正获取负抵扣)',
  points_after INT NOT NULL COMMENT '变动后积分',
  order_id     BIGINT UNSIGNED DEFAULT NULL COMMENT '关联订单ID',
  remark       VARCHAR(255) DEFAULT NULL COMMENT '备注',
  create_time  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_wallet (wallet_id),
  KEY idx_order (order_id),
  CONSTRAINT fk_precord_wallet FOREIGN KEY (wallet_id) REFERENCES wallet (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='积分记录表(积分获取与抵扣消耗)';

-- 14. 商品评价表
CREATE TABLE product_review (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  product_id    BIGINT UNSIGNED NOT NULL COMMENT '商品ID',
  order_item_id BIGINT UNSIGNED NOT NULL COMMENT '订单明细ID(确保购买后可评)',
  user_id       BIGINT UNSIGNED NOT NULL COMMENT '买家用户ID',
  content       VARCHAR(1000) NOT NULL COMMENT '文字评价',
  rating        TINYINT NOT NULL COMMENT '星级1-5',
  create_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_product (product_id),
  KEY idx_user (user_id),
  CONSTRAINT fk_preview_product FOREIGN KEY (product_id) REFERENCES product (id),
  CONSTRAINT fk_preview_item FOREIGN KEY (order_item_id) REFERENCES order_item (id),
  CONSTRAINT fk_preview_user FOREIGN KEY (user_id) REFERENCES user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品评价表(文字+五星评价)';

-- 15. 商家对买家评价表（购买评价与退货评价共用，按订单明细区分）
CREATE TABLE buyer_review (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  merchant_id   BIGINT UNSIGNED NOT NULL COMMENT '商家ID',
  user_id       BIGINT UNSIGNED NOT NULL COMMENT '买家用户ID',
  order_id      BIGINT UNSIGNED NOT NULL COMMENT '订单ID',
  order_item_id BIGINT UNSIGNED DEFAULT NULL COMMENT '订单明细ID',
  type          TINYINT NOT NULL DEFAULT 1 COMMENT '1购买评价 2退货评价',
  content       VARCHAR(1000) NOT NULL COMMENT '文字评价',
  rating        TINYINT NOT NULL COMMENT '星级1-5(影响买家商家好评率)',
  create_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time   DATETIME DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_item_type (order_item_id, type),
  KEY idx_merchant (merchant_id),
  KEY idx_user (user_id),
  KEY idx_merchant_item (merchant_id, order_item_id),
  KEY idx_user_time (user_id, create_time),
  CONSTRAINT fk_breview_merchant FOREIGN KEY (merchant_id) REFERENCES merchant (id),
  CONSTRAINT fk_breview_user FOREIGN KEY (user_id) REFERENCES user (id),
  CONSTRAINT fk_breview_order FOREIGN KEY (order_id) REFERENCES orders (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商家对买家评价表';

-- 16. 买家对商家服务评价表
CREATE TABLE merchant_review (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  user_id     BIGINT UNSIGNED NOT NULL COMMENT '买家用户ID',
  merchant_id BIGINT UNSIGNED NOT NULL COMMENT '被评价商家ID',
  order_id    BIGINT UNSIGNED NOT NULL COMMENT '订单ID',
  content     VARCHAR(1000) NOT NULL COMMENT '文字评价',
  rating      TINYINT NOT NULL COMMENT '星级1-5',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_user (user_id),
  KEY idx_merchant (merchant_id),
  CONSTRAINT fk_mreview_user FOREIGN KEY (user_id) REFERENCES user (id),
  CONSTRAINT fk_mreview_merchant FOREIGN KEY (merchant_id) REFERENCES merchant (id),
  CONSTRAINT fk_mreview_order FOREIGN KEY (order_id) REFERENCES orders (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='买家对商家服务评价表';

-- 17. 退货申请表
CREATE TABLE return_request (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  order_id      BIGINT UNSIGNED NOT NULL COMMENT '订单ID',
  order_item_id BIGINT UNSIGNED NOT NULL COMMENT '订单明细ID',
  user_id       BIGINT UNSIGNED NOT NULL COMMENT '买家用户ID',
  merchant_id   BIGINT UNSIGNED NOT NULL COMMENT '商家ID',
  reason        VARCHAR(500) NOT NULL COMMENT '退货原因',
  status        TINYINT NOT NULL DEFAULT 0 COMMENT '0待审核,1已通过,2已拒绝,3已完成,4已取消',
  apply_time    DATETIME NOT NULL COMMENT '退货发起时间(校验是否超收货24小时)',
  audit_time    DATETIME DEFAULT NULL COMMENT '审核时间',
  audit_by      BIGINT UNSIGNED DEFAULT NULL COMMENT '审核人(商家)ID',
  audit_remark  VARCHAR(500) DEFAULT NULL COMMENT '审核备注',
  create_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_order_item (order_item_id),
  KEY idx_user (user_id),
  KEY idx_merchant_status (merchant_id, status),
  CONSTRAINT fk_return_order FOREIGN KEY (order_id) REFERENCES orders (id),
  CONSTRAINT fk_return_item FOREIGN KEY (order_item_id) REFERENCES order_item (id),
  CONSTRAINT fk_return_user FOREIGN KEY (user_id) REFERENCES user (id),
  CONSTRAINT fk_return_merchant FOREIGN KEY (merchant_id) REFERENCES merchant (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='退货申请表';

-- 18. 模拟充值订单表
-- 用户自助充值时先落此表，(user_id, request_no) 唯一索引用于幂等，防重复提交重复加钱
CREATE TABLE recharge_order (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  request_no  VARCHAR(64) NOT NULL COMMENT '客户端幂等号(每次充值请求唯一,重试需复用)',
  user_id     BIGINT UNSIGNED NOT NULL COMMENT '充值用户ID',
  amount      DECIMAL(12,2) NOT NULL COMMENT '充值金额(元)',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_request (user_id, request_no),
  KEY idx_user_time (user_id, create_time),
  CONSTRAINT fk_recharge_user FOREIGN KEY (user_id) REFERENCES user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='模拟充值订单表(幂等防重复提交)';

-- 19. 商品议价报价表
-- 一次议价只买 1 件；成交价=买家出价；待回应3天、已接受后24小时下单有效
-- order_id 唯一索引 + 服务端条件更新，保证一次报价只能生成一笔订单
CREATE TABLE bargain (
  id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  product_id     BIGINT UNSIGNED NOT NULL COMMENT '商品ID',
  merchant_id    BIGINT UNSIGNED NOT NULL COMMENT '商家ID(冗余便于商家端查询)',
  buyer_id       BIGINT UNSIGNED NOT NULL COMMENT '买家用户ID',
  original_price DECIMAL(10,2) NOT NULL COMMENT '出价时商品折扣价快照',
  offer_price    DECIMAL(10,2) NOT NULL COMMENT '买家出价',
  agreed_price   DECIMAL(10,2) DEFAULT NULL COMMENT '商家接受后的成交价(=买家出价)',
  status         TINYINT NOT NULL DEFAULT 0 COMMENT '状态:0待回应,1已接受,2已拒绝,3已过期,4已下单',
  buyer_message  VARCHAR(200) DEFAULT NULL COMMENT '买家留言',
  reply_message  VARCHAR(200) DEFAULT NULL COMMENT '商家回应备注',
  order_id       BIGINT UNSIGNED DEFAULT NULL COMMENT '成交订单ID(唯一,防重复下单)',
  expire_time    DATETIME NOT NULL COMMENT '过期时间(待回应3天/已接受24小时)',
  reply_time     DATETIME DEFAULT NULL COMMENT '商家回应时间',
  create_time    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted        TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除:0否,1是',
  PRIMARY KEY (id),
  UNIQUE KEY uk_order (order_id),
  KEY idx_product_buyer (product_id, buyer_id),
  KEY idx_merchant_status (merchant_id, status),
  KEY idx_buyer (buyer_id),
  CONSTRAINT fk_bargain_product FOREIGN KEY (product_id) REFERENCES product (id),
  CONSTRAINT fk_bargain_merchant FOREIGN KEY (merchant_id) REFERENCES merchant (id),
  CONSTRAINT fk_bargain_buyer FOREIGN KEY (buyer_id) REFERENCES user (id),
  CONSTRAINT fk_bargain_order FOREIGN KEY (order_id) REFERENCES orders (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品议价报价表';

-- 20. 商家等级评估记录表
-- 半自动：评估只写建议(status=0)，管理员确认后才修改 merchant.level
CREATE TABLE merchant_level_eval (
  id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  merchant_id    BIGINT UNSIGNED NOT NULL COMMENT '商家ID',
  old_level      TINYINT      NOT NULL COMMENT '评估时等级',
  suggest_level  TINYINT      NOT NULL COMMENT '建议等级',
  final_level    TINYINT      DEFAULT NULL COMMENT '最终生效等级(待确认时为空)',
  satisfaction   DECIMAL(3,2) DEFAULT NULL COMMENT '满意度快照',
  gmv            DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '窗口成交额快照(已结算,不含退款)',
  order_count    INT          NOT NULL DEFAULT 0 COMMENT '窗口已结算明细数',
  review_count   INT          NOT NULL DEFAULT 0 COMMENT '窗口评价条数',
  return_rate    DECIMAL(5,2) NOT NULL DEFAULT 0 COMMENT '退货率(%)',
  reason         VARCHAR(255) DEFAULT NULL COMMENT '结论/原因',
  status         TINYINT      NOT NULL DEFAULT 0 COMMENT '0待确认,1已生效,2已忽略/无需处理',
  eval_time      DATETIME     NOT NULL COMMENT '评估时间',
  handle_time    DATETIME     DEFAULT NULL COMMENT '处理时间',
  handler        VARCHAR(50)  DEFAULT NULL COMMENT '处理人(A+管理员ID/system)',
  PRIMARY KEY (id),
  KEY idx_merchant_time (merchant_id, eval_time),
  KEY idx_status (status),
  CONSTRAINT fk_mlevel_eval_merchant FOREIGN KEY (merchant_id) REFERENCES merchant (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商家等级评估记录表';

-- 21. 手续费与等级评估全局配置表（单行，id=1）
CREATE TABLE commission_config (
  id                       TINYINT NOT NULL DEFAULT 1 COMMENT '固定为1',
  window_days              INT     NOT NULL DEFAULT 90 COMMENT '统计窗口天数',
  min_orders               INT     NOT NULL DEFAULT 5 COMMENT '参与评估的最少已结算明细数',
  min_reviews              INT     NOT NULL DEFAULT 3 COMMENT '参与评估的最少评价条数',
  auto_apply               TINYINT NOT NULL DEFAULT 0 COMMENT '0半自动(建议+确认),1自动生效',
  max_step                 INT     NOT NULL DEFAULT 1 COMMENT '单次最多调整级数',
  downgrade_protect_days   INT     NOT NULL DEFAULT 60 COMMENT '升级后降级保护天数',
  downgrade_confirm_times  INT     NOT NULL DEFAULT 2 COMMENT '连续未达标多少次才降级',
  update_time              DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='手续费与等级评估全局配置表(单行)';

INSERT INTO commission_config
  (id, window_days, min_orders, min_reviews, auto_apply, max_step, downgrade_protect_days, downgrade_confirm_times)
VALUES (1, 90, 5, 3, 0, 1, 60, 2);

-- 22. 首页轮播图表
-- 仅管理员后台配置，只支持跳商品详情与店铺页（不支持外链），读取时过滤失效目标
CREATE TABLE banner (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  title       VARCHAR(100)    DEFAULT NULL COMMENT '标题(后台识别/无障碍文案)',
  image_url   VARCHAR(255)    NOT NULL COMMENT '轮播图片URL(/upload/banner/xxx)',
  link_type   TINYINT         NOT NULL DEFAULT 1 COMMENT '跳转类型:1商品,2店铺',
  link_value  VARCHAR(32)     NOT NULL COMMENT '跳转目标ID(商品ID/商家ID)',
  sort_order  INT             NOT NULL DEFAULT 0 COMMENT '排序,越小越靠前',
  start_time  DATETIME        DEFAULT NULL COMMENT '生效开始时间,空=立即',
  end_time    DATETIME        DEFAULT NULL COMMENT '生效结束时间,空=长期',
  status      TINYINT         NOT NULL DEFAULT 1 COMMENT '状态:1启用,0停用',
  deleted     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除:0否,1是',
  create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME        DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_status_sort (status, sort_order),
  KEY idx_time (start_time, end_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='首页轮播图表';

-- 23. 商家处罚记录表
-- 两类处罚相互独立、可同时生效：1 限时封禁（到期按读取时判断自动失效，可续罚顺延）
-- 2 关店下架（持续到管理员解除；关店时把该商家已发布商品置为已下架，解除后不自动恢复）
CREATE TABLE merchant_punishment (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  merchant_id   BIGINT UNSIGNED NOT NULL COMMENT '商家ID',
  type          TINYINT         NOT NULL COMMENT '处罚类型:1限时封禁,2关店下架',
  reason        VARCHAR(255)    DEFAULT NULL COMMENT '处罚原因',
  start_time    DATETIME        NOT NULL COMMENT '处罚开始时间',
  end_time      DATETIME        DEFAULT NULL COMMENT '处罚结束时间(封禁到期/提前解除时间,关店为空)',
  status        TINYINT         NOT NULL DEFAULT 1 COMMENT '状态:1生效中,0已解除,2已到期',
  operator_id   BIGINT UNSIGNED DEFAULT NULL COMMENT '操作管理员ID',
  operator_name VARCHAR(64)     DEFAULT NULL COMMENT '操作管理员名称',
  create_time   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_merchant_type_status (merchant_id, type, status),
  KEY idx_merchant (merchant_id),
  CONSTRAINT fk_punishment_merchant FOREIGN KEY (merchant_id) REFERENCES merchant (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商家处罚记录表';

-- 24. 买家黑名单表
-- scope 区分拉黑范围：1 商家级（merchant_id 为拉黑商家），2 平台级（merchant_id 为空）
-- 仅拦截交易动作（加购/议价/商家接受报价/下单/按成交价下单），不影响登录、确认收货、退货、评价
-- 限期与永久共存（end_time 为空为永久）；到期按读取时懒清理，状态 1 生效中、0 已解除、2 已到期
-- 并发拉黑在事务内对 user 行加锁，同一 scope（商家级再按 merchant_id）只保留一条生效记录
CREATE TABLE buyer_blacklist (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  scope         TINYINT         NOT NULL COMMENT '拉黑范围:1商家级,2平台级',
  merchant_id   BIGINT UNSIGNED DEFAULT NULL COMMENT '商家ID(平台级为空)',
  user_id       BIGINT UNSIGNED NOT NULL COMMENT '被拉黑买家用户ID',
  reason        VARCHAR(255)    DEFAULT NULL COMMENT '拉黑原因(不向买家展示)',
  start_time    DATETIME        NOT NULL COMMENT '拉黑开始时间',
  end_time      DATETIME        DEFAULT NULL COMMENT '拉黑结束时间(为空表示永久)',
  status        TINYINT         NOT NULL DEFAULT 1 COMMENT '状态:1生效中,0已解除,2已到期',
  operator_type TINYINT         NOT NULL COMMENT '操作人类型:1商家,2管理员',
  operator_id   BIGINT UNSIGNED DEFAULT NULL COMMENT '操作人ID',
  operator_name VARCHAR(64)     DEFAULT NULL COMMENT '操作人名称',
  create_time   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_user_status (user_id, status),
  KEY idx_scope_merchant_status (scope, merchant_id, status),
  KEY idx_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='买家黑名单表';

-- 25. 订单交易约定表
-- 一笔订单可含多个商家，约定按 (order_id, merchant_id) 一店一约，唯一键防重复
-- 状态：0待商家确认 / 1待买家确认(商家改约) / 2已确认 / 3已拒绝 / 4已取消 / 5已完成(确认收货后自动关闭)
-- 约定时间必须早于「支付后7天」（自动确认收货时点），避免自动结算早于面交
-- 改约覆盖原记录并累计次数：双方各限2次、总5次；并发用条件更新（WHERE status=期望值）抢占
CREATE TABLE order_appointment (
  id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  order_id            BIGINT UNSIGNED NOT NULL COMMENT '订单ID',
  merchant_id         BIGINT UNSIGNED NOT NULL COMMENT '商家ID',
  user_id             BIGINT UNSIGNED NOT NULL COMMENT '买家ID',
  meet_time           DATETIME        NOT NULL COMMENT '约定交易时间',
  meet_place          VARCHAR(200)    NOT NULL COMMENT '约定交易地点',
  contact_name        VARCHAR(50)     NOT NULL COMMENT '联系人',
  contact_phone       VARCHAR(20)     NOT NULL COMMENT '联系电话',
  remark              VARCHAR(255)    DEFAULT NULL COMMENT '发起方留言',
  reply               VARCHAR(255)    DEFAULT NULL COMMENT '回应/拒绝原因',
  proposer            TINYINT         NOT NULL DEFAULT 1 COMMENT '发起方:1买家,2商家',
  status              TINYINT         NOT NULL DEFAULT 0 COMMENT '0待商家确认,1待买家确认,2已确认,3已拒绝,4已取消,5已完成',
  revision_count      INT             NOT NULL DEFAULT 0 COMMENT '改约总次数',
  buyer_revise_count  INT             NOT NULL DEFAULT 0 COMMENT '买家改约次数',
  merchant_revise_count INT           NOT NULL DEFAULT 0 COMMENT '商家改约次数',
  confirmed_time      DATETIME        DEFAULT NULL COMMENT '确认时间',
  create_time         DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time         DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_order_merchant (order_id, merchant_id),
  KEY idx_merchant_status (merchant_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单交易约定表';
