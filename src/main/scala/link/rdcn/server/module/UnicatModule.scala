package link.rdcn.server.module

import link.rdcn.client.UrlValidator
import link.rdcn.server.{Anchor, CrossModuleEvent, DftpActionRequest, DftpActionResponse, DftpGetStreamRequest, DftpGetStreamResponse, DftpModule, DftpPutStreamRequest, DftpPutStreamResponse, EventHandler, ServerContext}
import link.rdcn.struct.{DataFrame, DataStreamSource}
import link.rdcn.user.UserPrincipal
import link.rdcn.util.CodecUtils
import org.json.JSONArray
import link.rdcn.server.util.{AppConfiguration, getMongoUtil}

import java.io.File
import java.nio.file.Paths
import scala.collection.JavaConverters.asJavaIterableConverter

/**
 * @Author renhao
 * @Description:
 * @Data 2025/12/9 10:58
 * @Modified By:
 */
class UnicatModule extends DftpModule {
  val config = AppConfiguration.config
  val mongoUtil = new getMongoUtil(config)

  private val actionMethodService = new ActionMethod {
    override def accepts(request: DftpActionRequest): Boolean =

      request.getActionName() match {
        case "listDatasets" => true
        case "getDataSet" => true
        case _ => false
      }
    /**
    * action 操作：
     * args：actionName：String
     *       paramsBytes: Array[byte]
     *       paramsMap: Map[string, any]
     * return: Array[Byte]
    *
    * */


    override def doAction(request: DftpActionRequest, response: DftpActionResponse): Unit = {
      val map: Map[String, Any] = request.getParameterAsMap()

      request.getActionName() match {
        case "listDatasets" => response.sendData(CodecUtils.encodeString(new JSONArray(mongoUtil.listDataset().asJava).toString()))
        case "getDataSet" => response.sendData(CodecUtils.encodeString(mongoUtil.getDatasetMeta(map.get("datasetName").get.toString).toString))
        case _ => null
      }
    }
  }

  /**
   * 将获取到的df 持久化
   * */
  private val putStreamMethod = new PutStreamMethod {
    override def accepts(request: DftpPutStreamRequest): Boolean = true
    override def doPutStream(request: DftpPutStreamRequest, response: DftpPutStreamResponse): Unit = {
      request.getDataFrame().foreach(println)
    }
  }

  private val  dataFrameProvider = new DataFrameProviderService {
    override def accepts(dataFrameUrl: String): Boolean = true

    override def getDataFrame(dataFrameUrl: String, userPrincipal: UserPrincipal)(implicit ctx: ServerContext): DataFrame = {

      val filePathOption: Option[String] = mongoUtil.listDataframes(dataFrameUrl)
      val path = filePathOption.get

      DataStreamSource.filePath(new File("/Users/renhao/IdeaProjects/unicat-faird/src/test/resources/data"), true)
        .dataFrame
    }
  }


  override def init(anchor: Anchor, serverContext: ServerContext): Unit = {
    anchor.hook(new EventHandler {
      override def accepts(event: CrossModuleEvent): Boolean =
        event match {
          case r: CollectActionMethodEvent => true
          case r: CollectDataFrameProviderEvent => true
          case r: CollectPutStreamMethodEvent => true
          case _ => false
        }

      override def doHandleEvent(event: CrossModuleEvent): Unit =
        event match {
          case r: CollectActionMethodEvent => r.collect(actionMethodService)
          case r: CollectDataFrameProviderEvent => r.collect(dataFrameProvider)
          case r: CollectPutStreamMethodEvent => r.collect(putStreamMethod)
        }
    })
  }

  override def destroy(): Unit = {}
}
