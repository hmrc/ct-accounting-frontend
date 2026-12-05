/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package models.manageClient

import play.api.libs.json.{Json, OFormat}

case class AllClients(
  clientCount: Int,
  clientList: List[ClientList],
  clientNameStartChars: List[String]
) {

  /** one random id per client, assigned once when the list is stored in session */
  def withIds: AllClients =
    copy(clientList = clientList.map(_.copy(id = java.util.UUID.randomUUID().toString)))
}

object AllClients {
  implicit val format: OFormat[AllClients] = Json.format[AllClients]
}

case class ClientList(
  id: String = "", // session-only handle used in URLs, not from the backend
  utr: String,
  companyRegNo: Option[String],
  companyName: String,
  agentOwnRef: Option[String]
)

object ClientList {
  implicit val format: OFormat[ClientList] = Json.using[Json.WithDefaultValues].format[ClientList]
}
