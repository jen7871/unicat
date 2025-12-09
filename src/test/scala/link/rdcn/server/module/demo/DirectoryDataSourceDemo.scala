package link.rdcn.server.module.demo

import link.rdcn.client.DacpClient
import link.rdcn.dacp.cook.DacpCookModule
import link.rdcn.server.{DftpServer, DftpServerConfig}
import link.rdcn.server.module.{BaseDftpModule, DefaultUserPasswordAuthService, UnicatModule, UserPasswordAuthModule}
import link.rdcn.user.Credentials
import org.junit.jupiter.api.{AfterAll, BeforeAll, Test}

import java.io.File

/**
 * @Author renhao
 * @Description:
 * @Data 2025/12/9 14:00
 * @Modified By:
 */
object DirectoryDataSourceDemo{
  var server: DftpServer = _

  val fileDirectoryDataSourceModule = new FileDirectoryDataSourceModule
  fileDirectoryDataSourceModule.setRootDirectory(new File(getClass.getResource("/data").toURI))

  @BeforeAll
  def startServer(): Unit = {
    val modules = Array(
      new BaseDftpModule,
      new DacpCookModule,
      new UserPasswordAuthModule(new DefaultUserPasswordAuthService),
      fileDirectoryDataSourceModule
    )
    server = DftpServer.start(DftpServerConfig("0.0.0.0", 3102).withProtocolScheme("dacp"), modules)
  }

  @AfterAll
  def close(): Unit = {
    server.close()
  }
}

class DirectoryDataSourceDemo {

  @Test
  def getTest(): Unit = {
    val client = DacpClient.connect("dacp://0.0.0.0:3102", Credentials.ANONYMOUS)
    client.get("dacp://0.0.0.0:3102/").foreach(println)
    client.get("dacp://0.0.0.0:3102/relations").foreach(println)
    client.get("dacp://0.0.0.0:3102/relations/forum_hasMember_person-output.csv").foreach(println)
  }
}
