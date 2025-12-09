package link.rdcn.server.module

import link.rdcn.client.DacpClient
import link.rdcn.dacp.cook.DacpCookModule
import link.rdcn.server.{DftpServer, DftpServerConfig}
import link.rdcn.struct.DataFrame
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
    val bytes = client.doAction("hello")
    assert(CodecUtils.decodeString(bytes) == "Welcome")
  }

  @Test
  def getTest(): Unit = {
    val client = DacpClient.connect("dacp://0.0.0.0:3102", Credentials.ANONYMOUS)
    val df: DataFrame = client.get("dacp://0.0.0.0:3102/hello")
    assert(df.collect()(1).getAs[String](0) == "faird")
  }

}
