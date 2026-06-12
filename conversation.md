# 设计汉字相似度在线学习服务

> **Workspace:** /home/jiangyong/ws/bytedance/solo0601/JY-067/JY-067-16

---

**User**

设计一个「汉字相似度在线学习服务」，部署为常驻进程，监听 Kafka 消息队列中的用户反馈事件（汉字对 + 相似/不相似标签），实时更新用户自定义相似度映射表，并定期（每小时）将更新持久化到本地文件和数据库。

**Assistant**

我来帮你设计和实现这个「汉字相似度在线学习服务」。首先让我了解一下当前的项目环境。

让我进一步了解项目的核心代码和结构。

让我深入了解项目的核心代码结构，特别是用户自定义数据相关的实现。

让我读取几个核心文件来理解用户自定义数据的实现方式。


现在我对项目有了充分的了解。这是一个 Java 汉字相似度计算工具，基于 Maven 构建。让我设计并实现「汉字相似度在线学习服务」。


现在开始实现。首先，让我添加必要的依赖。



现在添加新的依赖到 dependencyManagement 和 dependencies 部分：



现在将依赖添加到实际的 dependencies 部分：





依赖添加完成。现在开始创建核心代码。首先创建可动态更新的用户自定义数据类：






现在创建用户反馈事件模型类：


现在创建相似度学习服务类，这是核心业务逻辑：





现在创建 Kafka 消费者服务类：







现在创建持久化服务。首先是文件持久化：









现在创建数据库持久化服务：





现在创建复合持久化服务和定时调度器：










现在创建定时持久化调度器：












现在创建配置类和服务主启动类：











现在创建服务主启动类：






现在创建配置文件和 SQL 脚本：













现在创建数据库初始化 SQL 脚本：








现在创建启动脚本，方便部署为常驻进程：








现在让我验证代码能否正常编译：








编译成功！让我给启动脚本添加执行权限，并创建一个简单的测试来验证基本功能：






现在创建一个简单的单元测试来验证核心功能：









让我运行测试来验证核心功能：








测试全部通过了！但是 logback.xml 有一个 XML 格式问题（开头有空白行），让我修复一下：









让我重新运行测试确认修复成功：








所有测试通过！让我完成最后的任务总结：










## 设计与实现完成 ✅

我已为你设计并实现了「汉字相似度在线学习服务」，这是一个常驻进程服务，具备以下核心能力：

### 📁 项目结构

```
src/main/java/com/github/houbb/nlp/hanzi/similar/learning/
├── HanziSimilarLearningService.java      # 服务主启动类
├── config/
│   └── LearningServiceConfig.java         # 服务配置
├── data/
│   └── DynamicUserDefineData.java         # 可动态更新的用户自定义数据
├── model/
│   └── FeedbackEvent.java                 # 用户反馈事件模型
├── service/
│   └── SimilarityLearningService.java     # 相似度学习核心服务
├── kafka/
│   └── FeedbackKafkaConsumer.java         # Kafka 消费者
├── persistence/
│   ├── PersistenceService.java            # 持久化接口
│   ├── FilePersistenceService.java        # 文件持久化
│   ├── DatabasePersistenceService.java    # 数据库持久化
│   └── CompositePersistenceService.java   # 复合持久化
└── scheduler/
    └── PersistenceScheduler.java          # 定时持久化调度器
```

### 🔧 核心功能

| 模块 | 说明 |
|:---|:---|
| **Kafka 消息监听** | 消费 `hanzi-similarity-feedback` 主题的用户反馈事件（汉字对 + 相似/不相似标签） |
| **实时学习更新** | 基于增量学习算法，实时调整用户自定义相似度映射表 |
| **双向同步** | 汉字对 A-B 和 B-A 的相似度自动保持一致 |
| **文件持久化** | 每小时将数据持久化到本地文件 `data/hanzi_similar_learned.txt` |
| **数据库持久化** | 可选的数据库持久化（支持 H2/MySQL），自动建表 |
| **优雅关闭** | 关闭时自动执行最终持久化，确保数据不丢失 |

### 🎯 学习算法

采用**增量学习策略**：
- 以基础相似度计算值或已有自定义值为起点
- 根据正/负反馈比例向目标值靠近
- 学习率随反馈次数增加而衰减（对数衰减），确保收敛
- 相似度值限制在 [0, 1] 范围内

### 📝 Kafka 消息格式

支持 JSON 格式：
```json
{
  "charOne": "人",
  "charTwo": "入",
  "similar": true,
  "userId": "user001",
  "source": "web"
}
```

也支持简单 CSV 格式：`人,入,true,user001`

### 🚀 部署方式

```bash
# 启动服务
./bin/start.sh

# 停止服务
./bin/stop.sh

# 或直接运行主类
java com.github.houbb.nlp.hanzi.similar.learning.HanziSimilarLearningService
```

### ⚙️ 配置项

在 [application.properties](file:///home/jiangyong/ws/bytedance/solo0601/JY-067/JY-067-16/src/main/resources/application.properties) 中配置：

| 配置项 | 默认值 | 说明 |
|:---|:---|:---|
| `kafka.bootstrap.servers` | `localhost:9092` | Kafka 地址 |
| `kafka.topic` | `hanzi-similarity-feedback` | 反馈主题 |
| `persistence.file.path` | `data/hanzi_similar_learned.txt` | 文件持久化路径 |
| `persistence.db.url` | 空 | 数据库 URL（留空则禁用） |
| `persistence.interval.seconds` | `3600` | 持久化间隔（1小时） |
| `learning.rate` | `0.05` | 学习率 |

### ✅ 验证结果

- 代码编译通过 ✅
- 9 个单元测试全部通过 ✅
- 与原有汉字相似度库无缝集成 ✅

服务可以作为独立的常驻进程部署，实时消费 Kafka 中的用户反馈，持续优化汉字相似度映射表。

---

