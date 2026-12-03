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

package security

import play.silhouette.api.actions.{SecuredRequest, UserAwareRequest}
import play.silhouette.api.{LoginEvent, LoginInfo, LogoutEvent}
import play.silhouette.impl.providers.CredentialsProvider
import config.{FrontendAppConfig, TrackingConsentConfig}
import connectors.ApplicationClient
import connectors.ApplicationClient.ApplicationNotFound
import connectors.UserManagementClient.InvalidCredentialsException
import connectors.exchange.FrameworkId
import play.api.mvc.Results.Redirect
import controllers.routes
import forms.SignInForm
import forms.SignInForm.Data
import helpers.NotificationType.*
import helpers.NotificationTypeHelper

import javax.inject.{Inject, Singleton}
import models.*
import play.api.data.Form
import play.api.i18n.Messages
import play.api.mvc.*
import play.api.mvc.Results.Ok
import play.twirl.api.Html
import uk.gov.hmrc.http.HeaderCarrier
import views.html.index.SignIn2

import scala.concurrent.{ExecutionContext, Future}

@Singleton
class SignInService @Inject() (
  config: FrontendAppConfig,
  signInTemplate: SignIn2,
  secEnv: _root_.config.SecurityEnvironment,
  applicationClient: ApplicationClient,
  notificationTypeHelper: NotificationTypeHelper,
  formWrapper: SignInForm)(implicit val ec: ExecutionContext) {
  import notificationTypeHelper._

  def signInUser(user: CachedUser,
    redirect: Result = Redirect(routes.HomeController.present())
  )(implicit request: Request[_], hc: HeaderCarrier): Future[Result] = {
    if (user.lockStatus == "LOCKED") {
      Future.successful(Redirect(routes.LockAccountController.present).addingToSession("email" -> user.email))
    } else {
      def signIn(app: Option[ApplicationData]) = for {
        authenticator <- secEnv.authenticatorService.create(LoginInfo(CredentialsProvider.ID, user.userID.toString()))
        // Returns a new user session containing the authenticator
        session <- secEnv.authenticatorService.init(authenticator)
        // Embeds the user session into the result
        result <- secEnv.authenticatorService.embed(session, redirect)
      } yield {
        secEnv.eventBus.publish(LoginEvent(SecurityUser(user.userID.toString()), request))
        result
      }

      applicationClient.findApplication(user.userID, FrameworkId).map { appData =>
        signIn(Some(appData))
      } recover {
        case _: ApplicationNotFound => signIn(None)
      } flatMap identity
    }
  }

  def showErrorLogin(data: Data, errorMsg: String = "signIn.invalid")(
    implicit user: Option[CachedData], request: Request[_], flash: Flash, messages: Messages): Result = {
//    implicit val feedBackUrl: String = config.feedbackUrl
//    implicit val trackingConsentConfig: TrackingConsentConfig = config.trackingConsentConfig
//    Ok(views.html.index.signin(
//      formWrapper.form.fill(SignInForm.Data(signIn = data.signIn, signInPassword = "", route = data.route)),
//      Some(danger(errorMsg))
//    ))
    Ok(signInView(
      formWrapper.form.fill(SignInForm.Data(signIn = data.signIn, signInPassword = "", route = data.route)),
      Some(danger(errorMsg))
    ))
  }

  private def signInView(form: Form[SignInForm.Data], notification: Option[(helpers.NotificationType, String)] = None)(
    implicit request: Request[_], user: Option[models.CachedData], flash: Flash, messages: Messages): Html = {
    implicit val feedBackUrl: String = config.feedbackUrl
    implicit val trackingConsentConfig: TrackingConsentConfig = config.trackingConsentConfig
    if (config.enablePlayHmrcSignInView) {
      signInTemplate(form, notification)
    } else {
      views.html.index.signin(form, notification)
    }
  }

  def logOutAndRedirectUserAware(successAction: Result, failAction: Result)(implicit request: Request[_]): Future[Result] = {
    secEnv.authenticatorService.retrieve.map {
      case Some(authenticator) =>
        request match {
          case sr: SecuredRequest[_, _] =>
            secEnv.eventBus.publish(LogoutEvent(sr.identity, request))
          case uar: UserAwareRequest[_, _] =>
            uar.identity.foreach { identity =>
              secEnv.eventBus.publish(LogoutEvent(identity, request))
            }
          case _ => ()
        }
        secEnv.authenticatorService.discard(authenticator, successAction)
      case None => Future.successful(failAction)
    }.flatMap(identity)
  }

  def notAuthorised(request: RequestHeader, hc: HeaderCarrier)(implicit messages: Messages): Future[Result] = {
    val sec = request.asInstanceOf[SecuredRequest[SecurityEnvironment, AnyContent]]
    secEnv.userService.refreshCachedUser(UniqueIdentifier(sec.identity.userID))(hc, sec).map {
      case cd: CachedData if cd.user.isActive => Redirect(routes.HomeController.present()).flashing(
        danger("access.denied"))
      case _ => Redirect(routes.ActivationController.present).flashing(danger("access.denied"))
    } recoverWith {
      case ice: InvalidCredentialsException =>
        val signInAction = Redirect(routes.SignInController.present)
        logOutAndRedirectUserAware(signInAction, signInAction)(sec)
    }
  }
}
