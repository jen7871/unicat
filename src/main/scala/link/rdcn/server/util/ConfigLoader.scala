package link.rdcn.server.util

import java.io.InputStream
import java.util.Properties
import scala.util.Try

/**
 * 通用配置加载器，用于从 resources/application.properties 文件加载配置。
 */
object ConfigLoader {
  private val props = new Properties()
  private val configFileName = "application.properties"

  // 在对象初始化时加载配置
  Try {
    val inputStream: InputStream = getClass.getClassLoader.getResourceAsStream(configFileName)
    if (inputStream != null) {
      // ****** 关键修改：使用 InputStreamReader 显式指定 UTF-8 编码 ******
      val reader = new java.io.InputStreamReader(inputStream, java.nio.charset.StandardCharsets.UTF_8)
      props.load(reader) // 从 Reader 加载
      reader.close()
      // ***************************************************************
    } else {
      throw new RuntimeException(s"Configuration file '$configFileName' not found in classpath.")
    }
  } match {
    case scala.util.Failure(e) =>
      println(s"Error loading configuration: ${e.getMessage}")
      sys.exit(1)
    case _ =>
      println("Configuration loaded successfully.")
  }

  /**
   * 根据键获取配置值 (String)
   */
  def getString(key: String, defaultValue: String = null): String =
    Option(props.getProperty(key)).getOrElse(defaultValue)

  /**
   * 根据键获取配置值 (Int)
   */
  def getInt(key: String, defaultValue: Int = 0): Int =
    Try(getString(key).toInt).getOrElse(defaultValue)
}

// 定义用于封装外部 URI 的 Case Class
case class ExternalUriConfig(
                              externalDomain: String,
                              externalPort: Int
                            )

/**
 * 集中封装所有 MongoDB 和应用配置
 */
case class AppConfiguration(
                             mongoUsername: String,
                             mongoPassword: String,
                             mongoHost: String,
                             mongoPort: Int,
                             dbName: String,
                             collectionName: String,
                             maxRetries: Int,
                             dataFeedStation: String,
                             externalUri: ExternalUriConfig,
                             datasetBasePathField: String
                           )

object AppConfiguration {
  // 使用 ConfigLoader 加载配置并创建配置实例
  val config: AppConfiguration = AppConfiguration(
    mongoUsername = ConfigLoader.getString("mongo.username"),
    mongoPassword = ConfigLoader.getString("mongo.password"),
    mongoHost = ConfigLoader.getString("mongo.host"),
    mongoPort = ConfigLoader.getInt("mongo.port", 27017),
    dbName = ConfigLoader.getString("mongo.db-name"),
    collectionName = ConfigLoader.getString("mongo.collection-name"),
    maxRetries = ConfigLoader.getInt("app.max-retries", 3),
    dataFeedStation = ConfigLoader.getString("app.data-feed-station"),
    externalUri = ExternalUriConfig(
      externalDomain = ConfigLoader.getString("host.external.domain","0.0.0.0"),
      externalPort = ConfigLoader.getInt("host.external.port", 3101)
    ),
    datasetBasePathField = ConfigLoader.getString("app.dataset-base-path-field", "basePath")
  )
}