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

package services

import connectors.SchemeClient
import connectors.SchemeClient.SchemePreferencesNotFound
import controllers.routes
import helpers.NotificationTypeHelper
import models.UniqueIdentifier
import play.api.i18n.Messages
import play.api.mvc.Result
import play.api.mvc.Results.Redirect
import uk.gov.hmrc.http.HeaderCarrier

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class NavigationService @Inject()(
//                                   schemeClient: SchemeClient,
                                   notificationTypeHelper: NotificationTypeHelper
                                 )(implicit val ec: ExecutionContext) {
/*
  private def fetchSchemes(applicationId: UniqueIdentifier)(implicit hc: HeaderCarrier): Future[List[String]] =
    for {
      schemes <- schemeClient
        .getSchemePreferences(applicationId)
        .map(_.schemes)
        .recover {
          case _: SchemePreferencesNotFound => Nil
        }
    } yield
      schemes
 */

/*
  def navigateAfterSchemeSelection(applicationId: UniqueIdentifier)(implicit hc: HeaderCarrier): Future[Result] = {
    for {
      schemes <- fetchSchemes(applicationId)
    } yield {
      if (schemes.size == 1) {
        Redirect(controllers.routes.SchemePreferencesController2.presentCheck)
      } else {
        Redirect(controllers.routes.SchemePreferencesController2.presentRank1)
      }
    }
  }

  def navigateAfterRank1(applicationId: UniqueIdentifier)(implicit hc: HeaderCarrier): Future[Result] = {
    for {
      schemes <- fetchSchemes(applicationId)
    } yield {
      if (schemes.size > 2) {
        Redirect(controllers.routes.SchemePreferencesController2.presentRank2)
      } else {
        Redirect(controllers.routes.SchemePreferencesController2.presentCheck)
      }
    }
  }
 */

//  def navigateAfterRank2: Future[Result] = Future.successful(Redirect(routes.SchemePreferencesController2.presentCheck))

  def unauthorised(implicit messages: Messages): Future[Result] = {
    import notificationTypeHelper.*
    Future.successful(Redirect(routes.HomeController.present()).flashing(danger("access.denied")))
  }
}
