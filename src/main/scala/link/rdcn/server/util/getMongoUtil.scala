package link.rdcn.server.util

import com.mongodb.client.MongoClients
import com.mongodb.client.{MongoClient, MongoCollection, MongoDatabase}
import com.mongodb.client.model.Projections
import com.mongodb.{ConnectionString, MongoClientSettings, MongoException, MongoSocketOpenException}
import demo.testMongo.trimDatasetPath
import org.bson.Document

import java.io.File
import scala.collection.JavaConverters._
import scala.util.Try
import java.net.{URI, URL, URLEncoder}
import java.nio.charset.StandardCharsets

/**
 * MongoDB 数据读取工具类，使用纯 Scala 配置对象进行初始化。
 *
 * @param appConfig 包含所有连接和业务参数的配置对象
 */
class getMongoUtil(appConfig: AppConfiguration) {

  // 从配置对象中解构出所需的属性
  private val mongoUsername = appConfig.mongoUsername
  private val mongoPassword = appConfig.mongoPassword
  private val mongoHost = appConfig.mongoHost
  private val mongoPort = appConfig.mongoPort
  private val dbName = appConfig.dbName
  private val collectionName = appConfig.collectionName
  private val maxRetries = appConfig.maxRetries
  private val dataFeedStation = appConfig.dataFeedStation
  private val externalConfig = appConfig.externalUri
  private val datasetBasePathField = appConfig.datasetBasePathField

  // 内部连接状态
  private var client: Option[MongoClient] = None
  private var db: Option[MongoDatabase] = None
  private var collection: Option[MongoCollection[Document]] = None

  /**
   * URL 编码辅助函数
   */
  private def encode(s: String): String =
    URLEncoder.encode(s, StandardCharsets.UTF_8.toString).replaceAll("\\+", "%20")

  /**
   * 连接到 MongoDB
   * 对应 Python 的 _connect_mongo
   */
  private def connectMongo(): Unit = {
    if (client.isDefined) return

    val encodedUsername = encode(mongoUsername)
    val encodedPassword = encode(mongoPassword)

    val mongoUri = s"mongodb://$encodedUsername:$encodedPassword@$mongoHost:$mongoPort/"

    Try {
      val connectionString = new ConnectionString(mongoUri)
      val settings = MongoClientSettings.builder()
        .applyConnectionString(connectionString)
        .build()

      val newClient = MongoClients.create(settings)
      newClient.getDatabase(dbName).runCommand(new Document("ping", 1))

      client = Some(newClient)
      db = Some(newClient.getDatabase(dbName))
      collection = Some(db.get.getCollection(collectionName))

      println(s"Successfully connected to database '$dbName' and collection '$collectionName'.")

    } match {
      case scala.util.Success(_) =>
      case scala.util.Failure(e) =>
        println(s"Error connecting to the database: ${e.getMessage}")
        client = None
        db = None
        collection = None
    }
  }

  /**
   * 读取文档，支持分页和字段投影 (与之前版本逻辑相同)
   */
  def readDocuments(
                     query: Document = new Document(),
                     fieldsToInclude: Option[List[String]] = None,
                     pageNumber: Option[Int] = None,
                     pageSize: Option[Int] = None
                   ): Option[List[Document]] = {

    for (attempt <- 0 to maxRetries) {

      if (client.isEmpty) {
        connectMongo()
      }

      if (client.isEmpty || collection.isEmpty) {
        if (attempt < maxRetries) {
          println(s"连接失败。正在尝试第 ${attempt + 1}/${maxRetries} 次重连...")
          Thread.sleep(1000)
        } else {
          println(s"达到最大重试次数 ($maxRetries)，无法重新连接。")
          return None
        }
      } else {
        return Try {
          val coll = collection.get
          val projection: Document = fieldsToInclude.map { fields =>
            val p = new Document("_id", 0)
            fields.foreach(field => p.append(field, 1))
            p
          }.getOrElse(new Document("_id", 0))

          var findIterable = coll.find(query).projection(projection)

          (pageNumber, pageSize) match {
            case (Some(page), Some(size)) if page > 0 && size > 0 =>
              val skipCount = (page - 1) * size
              findIterable = findIterable.skip(skipCount).limit(size)
            case _ =>
          }
          findIterable.asScala.toList

        } match {
          case scala.util.Success(documentsList) =>
            Some(documentsList)
          case scala.util.Failure(e: MongoSocketOpenException) =>
            println(s"连接失败。正在尝试第 ${attempt + 1}/${maxRetries} 次重连...")
            Thread.sleep(1000)
            client = None
            db = None
            collection = None
            None
          case scala.util.Failure(e: Exception) =>
            println(s"在查询过程中发生意外错误: ${e.getMessage}")
            return None
        }
      }
    }
    None
  }

  /**
   * 关闭 MongoDB 客户端连接。
   */
  def closeConnection(): Unit = {
    client.foreach { c =>
      c.close()
      println("\nMongoDB 连接已关闭。")
    }
    client = None
    db = None
    collection = None
  }

  /**
   * 列出数据集名称，并格式化为 URI
   */
  def listDataset(page: Int = 1, limit: Int = 10): List[String] = {
    val fieldsToInclude = List("nameZh")
    val query = new Document("dataCenterName", dataFeedStation)

    readDocuments(query, Some(fieldsToInclude)).map { documentsList =>
      documentsList.map { doc =>
        val nameZh = doc.getString("nameZh")
        s"dacp://${externalConfig.externalDomain}:${externalConfig.externalPort}/$nameZh"
      }
    }.getOrElse(List.empty)
  }

  /**
   * 获取元数据信息
   * @param datasetName
   * @return
   */
  def getDatasetMeta(datasetName: String): Option[String] = {
    parseDatasetName(datasetName).flatMap { parsedDatasetName =>
      val query = new Document("nameZh", parsedDatasetName)
      readDocuments(query).flatMap(_.headOption.map(_.toJson()))
    }
  }

  /**
   * 根据 datasetName 获取单个文件基础路径的字符串。
   * 对应 Python 代码中新增的工具函数，用于获取单个路径字符串。
   * * @param datasetName 格式为 dacp://.../数据集名称 的 URI
   * @return 单个文件基础路径字符串的 Option[String]，如果未找到则返回 None
   */
  def listDataframes(datasetName: String): Option[String] = {

    // 1. 解析数据集名称
    parseDatasetName(datasetName).flatMap { parsedDatasetName =>

      // 2. 准备查询：只获取存储基础路径的字段
      val fieldsToInclude = List(datasetBasePathField)
      val query = new Document("nameZh", parsedDatasetName)

      // 3. 读取文档
      readDocuments(query, Some(fieldsToInclude)).flatMap { documentsList =>

        // 4. 从第一个文档中提取路径字段的值
        documentsList.headOption.map { doc =>

          // 使用 getString 方法直接获取存储路径的字符串
          val basePath = doc.getString(datasetBasePathField)
          val baseFile = new File(basePath, trimDatasetPath(datasetName).getOrElse(""))

          // 返回路径字符串
          baseFile.getPath
        }
      }
    }



  }

  // ... (其他方法和辅助函数保持不变) ...

  /**
   * 获取文件大小
   * @param datasetName
   * @return
   */

  def getDataframesLength(datasetName: String): Int = {
    parseDatasetName(datasetName).flatMap { parsedDatasetName =>
      val fieldsToInclude = List("fileNumber")
      val query = new Document("nameZh", parsedDatasetName)

      readDocuments(query, Some(fieldsToInclude)).flatMap { documentsList =>
        documentsList.headOption.map { doc =>
          Try(doc.getInteger("fileNumber").intValue()).getOrElse {
            Try(doc.getString("fileNumber").toInt).getOrElse(0)
          }
        }
      }
    }.getOrElse(0)
  }

  private def parseDatasetName(datasetName: String): Option[String] = {
    Try {
      val url = new URI(datasetName)
      url.getPath.stripPrefix("/").split('/').head
    }.toOption
  }

  import scala.util.Try
  def trimDatasetPath(fullUri: String): Option[String] = {
    Try {
      // 1. 解析 URI
      val uri = new URI(fullUri)
      val fullPath = uri.getPath
      val pathWithoutLeadingSlash = fullPath.drop(1)
      val firstSlashIndex = pathWithoutLeadingSlash.indexOf("/")

      // 5. 截取并添加开头的斜杠
      if (firstSlashIndex != -1) {
        "/" + pathWithoutLeadingSlash.substring(firstSlashIndex + 1)
      } else {
        ""
      }
    }.toOption.filter(_.nonEmpty)
  }

}