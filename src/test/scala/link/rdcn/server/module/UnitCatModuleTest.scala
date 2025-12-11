package link.rdcn.server.module

import link.rdcn.client.DacpClient
import link.rdcn.dacp.cook.DacpCookModule
import link.rdcn.server.{DftpServer, DftpServerConfig}
import link.rdcn.struct.{DFRef, DataFrame}
import link.rdcn.user.Credentials
import link.rdcn.util.CodecUtils
import org.junit.jupiter.api.{AfterAll, BeforeAll, Test}


/**
 * @Author renhao
 * @Description:
 * @Data 2025/12/9 13:38
 * @Modified By:
 */
object UnitCatModuleTest{

  var server: DftpServer = _

  @BeforeAll
  def startServer(): Unit = {
    val modules = Array(
      new BaseDftpModule,
      new DacpCookModule,
      new UserPasswordAuthModule(new DefaultUserPasswordAuthService),
      new UnicatModule
    )
    server = DftpServer.start(DftpServerConfig("0.0.0.0", 3102).withProtocolScheme("dacp"), modules)
  }

  @AfterAll
  def close(): Unit = {
    server.close()
  }
}

class UnitCatModuleTest {

  @Test
  def actionTest(): Unit = {
    val client = DacpClient.connect("dacp://0.0.0.0:3102", Credentials.ANONYMOUS)
    val bytes = client.doAction("listDatasets")
    println(CodecUtils.decodeString(bytes))
//    assert(CodecUtils.decodeString(bytes) == "Hello")
  }

  @Test
  def actionTest1(): Unit = {
    val client = DacpClient.connect("dacp://0.0.0.0:3102", Credentials.ANONYMOUS)
    val bytes = client.doAction("getDataSet", Map("datasetName"->"dacp://10.0.87.116:3101/ChatGPT优化提示库"))
    println(CodecUtils.decodeString(bytes))
    //    assert(CodecUtils.decodeString(bytes) == "Hello")
  }

  @Test
  def actionTest2(): Unit = {
    val client = DacpClient.connect("dacp://0.0.0.0:3102", Credentials.ANONYMOUS)
    val df = client.get("dacp://0.0.0.0:3102/ChatGPT优化提示库/nodes/")
    df.foreach(println)
    //    assert(CodecUtils.decodeString(bytes) == "Hello")
  }


  @Test
  def getTest(): Unit = {
    val client = DacpClient.connect("dacp://0.0.0.0:3102", Credentials.ANONYMOUS)
    val df: DataFrame = client.get("dacp://0.0.0.0:3102/ChatGPT优化提示库/nodes/")
//    df.collect().map(_.getAs[DFRef](7)).map(_.url).foreach(println)
    df.foreach(println)
  }

}
