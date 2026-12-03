/*
 * Copyright 2023 HM Revenue & Customs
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

package models

import play.silhouette.api.Identity
import play.api.libs.json._

/**
 * A model for the user. This should represent the logged in user, so it should contain information the user itself,
 * roles and status of the user.
 */
case class SecurityUser(userID: String) extends Identity

case class CachedUser(
  userID: UniqueIdentifier,
  firstName: String,
  lastName: String,
  preferredName: Option[String],
  email: String,
  isActive: Boolean,
  lockStatus: String
) {
  override def toString: String =
    s"CachedUser[userID=$userID," +
      s"firstName=$firstName," +
      s"lastName=$lastName," +
      s"preferredName=$preferredName," +
      s"email=<obfuscated>," +
      s"lockStatus=$lockStatus"
}

object CachedUser {
  implicit val userJsonFormats: OFormat[CachedUser] = Json.format[CachedUser]
}

case class CachedData(
  user: CachedUser,
  application: Option[ApplicationData]
)

case class CachedDataWithApp(
  user: CachedUser,
  application: ApplicationData
)

object CachedData {
  implicit val dataJsonFormats: OFormat[CachedData] = Json.format[CachedData]
}
