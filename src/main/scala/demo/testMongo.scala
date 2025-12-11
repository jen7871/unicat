package demo

import link.rdcn.server.util.{AppConfiguration, getMongoUtil}

import java.io.File
import java.net.URI

object testMongo {

  def main(args: Array[String]): Unit = {

    val config = AppConfiguration.config

    // 打印关键配置信息 (用于调试)
//    println(s"Loaded DB Name: ${config.dbName}")
//    println(s"Loaded Collection: ${config.collectionName}")
//    println(s"Target Station: ${config.dataFeedStation}")
    println("-" * 40)


    val mongoUtil = new getMongoUtil(config)


    val datasets = mongoUtil.listDataset()

    if (datasets.nonEmpty) {
      println(s"成功列出 ${datasets.size} 个数据集 URI:")
      println(datasets)
//      println(Json.toJson(datasets).toString())
//      datasets.foreach(ds => println(s"  -> $ds"))
    } else {
      println("未找到任何数据集 (请检查 MongoDB 中是否有数据匹配 dataCenterName)。")
    }
    println("-" * 40)



    // --- 演示 2: getDatasetMeta ---
    println("=== DEMO 2: Get Dataset Metadata ===")
    datasets.headOption match {
      case Some(firstDatasetUri) =>
        println(s"尝试获取第一个数据集的元数据: $firstDatasetUri")
        val meta = mongoUtil.getDatasetMeta(firstDatasetUri)

        meta match {
          case Some(jsonMeta) =>
            println("获取成功 (JSON 格式):")
            // 打印 JSON 字符串，格式化后更易读（如果使用支持的库，可以进行美化）
            println(jsonMeta)
          case None =>
            println("未找到该数据集的元数据。")
        }
      case None =>
        println("列表中无数据集，跳过元数据获取演示。")
    }
    println("-" * 40)


    // --- 演示 3 : listDataframes ---
    val datasetUri = "dacp://10.0.87.116:3101/ChatGPT优化提示库/2335/235/23"

    val filePathOption: Option[String] = mongoUtil.listDataframes(datasetUri)

//    filePathOption match {
//      case Some(path) =>
//        println(s"获取到的文件路径是: $path"+ new URI(datasetUri).getPath.substring(1)) // 输出单个字符串路径
//      case None =>
//        println("未找到该数据集对应的文件路径。")
//    }
//    println("-" * 40)

    println(filePathOption)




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
