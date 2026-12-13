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

package models.page

import uk.gov.hmrc.govukfrontend.views.viewmodels.content.Text
import uk.gov.hmrc.govukfrontend.views.viewmodels.radios.RadioItem

case class RankedSchemesPage(schemes: Seq[String]) {

  def schemesAsRadioItems: Seq[RadioItem] = schemes.map( value =>
    RadioItem(value = Some(value), content = Text(value))
  )
}

/*
object RankedSchemesPage {
  implicit class schemesToRadioItems(schemes: Seq[String]) {
    def toCached: models.CachedUser =
      models.CachedUser(exchUser.userId, exchUser.firstName, exchUser.lastName,
        exchUser.preferredName, exchUser.email, exchUser.isActive, exchUser.lockStatus)
  }
}
*/
