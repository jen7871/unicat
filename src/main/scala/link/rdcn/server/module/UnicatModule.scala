package link.rdcn.server.module

import link.rdcn.server.{Anchor, CrossModuleEvent, DftpActionRequest, DftpActionResponse, DftpGetStreamRequest, DftpGetStreamResponse, DftpModule, DftpPutStreamRequest, DftpPutStreamResponse, EventHandler, ServerContext}
import link.rdcn.struct.DataFrame
import link.rdcn.user.UserPrincipal
import link.rdcn.util.CodecUtils

/**
 * @Author renhao
 * @Description:
 * @Data 2025/12/9 10:58
 * @Modified By:
 */
class UnicatModule extends DftpModule {

  private val actionMethodService = new ActionMethod {
    override def accepts(request: DftpActionRequest): Boolean =
      request.getActionName() == "hello"

    /**
    * action 操作：
     * args：actionName：String
     *       paramsBytes: Array[byte]
     *       paramsMap: Map[string, any]
     * return: Array[Byte]
    *
    * */

    override def doAction(request: DftpActionRequest, response: DftpActionResponse): Unit = {

      request.getActionName() match {
        case "hello" => response.sendData(CodecUtils.encodeString("Welcome"))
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
    override def accepts(dataFrameUrl: String): Boolean =
      dataFrameUrl == "dacp://0.0.0.0:3102/hello"

    override def getDataFrame(dataFrameUrl: String, userPrincipal: UserPrincipal)(implicit ctx: ServerContext): DataFrame = {
      DataFrame.fromSeq(Seq("welcome","faird"))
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
