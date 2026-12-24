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

package controllers

import config.{FrontendAppConfig, SecurityEnvironment}
import connectors.ApplicationClient.PersonalDetailsNotFound
import connectors.exchange.CivilServiceExperienceDetails.*
import connectors.exchange.address.LivesInUk
import connectors.exchange.address.{InternationalAddress => InternationalAddressEx}
import connectors.exchange.SelectedSchemes
import connectors.{ApplicationClient, ReferenceDataClient, SchemeClient, UserManagementClient}
import forms.FastPassForm.*
import forms.PersonalDetailsForm
import forms.address.LiveInUKForm
import forms.address.InternationalAddressForm
import helpers.NotificationType.*
import helpers.NotificationTypeHelper

import javax.inject.{Inject, Singleton}
import mappings.{Address, DayMonthYear}
import models.page.AddressPage
import models.{ApplicationRoute, CachedDataWithApp}

import java.time.LocalDate
import play.api.data.Form
import play.api.i18n.Messages
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents, Request, Result}
import play.twirl.api.Html
import security.Roles.{EditPersonalDetailsAndContinueRole, EditPersonalDetailsRole}
import security.SilhouetteComponent
import uk.gov.hmrc.http.HeaderCarrier
import views.html.address.{DoYouLiveInTheUK, InternationalAddress, Review}
import views.html.application.PersonalDetails2

import scala.concurrent.{ExecutionContext, Future}

@Singleton
class AddressController @Inject()(
                                   config: FrontendAppConfig,
                                   mcc: MessagesControllerComponents,
                                   doYouLiveInTheUKTemplate: DoYouLiveInTheUK,
                                   internationalAddressTemplate: InternationalAddress,
                                   personalDetailsTemplate: PersonalDetails2,
                                   reviewTemplate: Review,
                                   val secEnv: SecurityEnvironment,
                                   val silhouetteComponent: SilhouetteComponent,
                                   val notificationTypeHelper: NotificationTypeHelper,
                                   applicationClient: ApplicationClient,
                                   schemeClient: SchemeClient,
                                   userManagementClient: UserManagementClient,
                                   refDataClient: ReferenceDataClient,
                                   internationalAddressForm: InternationalAddressForm,
                                   liveInUKForm: LiveInUKForm,
                                   formWrapper: PersonalDetailsForm)(implicit val ec: ExecutionContext)
  extends BaseController(config, mcc) with PersonalDetailsToExchangeConverter {

  import notificationTypeHelper._

  private sealed trait OnSuccess

  private case object ContinueToNextStepInJourney extends OnSuccess

  private case object RedirectToTheDashboard extends OnSuccess

  def presentAndContinue: Action[AnyContent] = CSRSecureAppAction(EditPersonalDetailsRole) { implicit request =>
    implicit user =>
      personalDetails(afterSubmission = ContinueToNextStepInJourney)
  }

  def present: Action[AnyContent] = CSRSecureAppAction(EditPersonalDetailsRole) { implicit request =>
    implicit user =>
      personalDetails(afterSubmission = RedirectToTheDashboard)
  }
/*
  def presentDoYouLiveInTheUK: Action[AnyContent] = CSRSecureAppAction(EditPersonalDetailsRole) { implicit request =>
    implicit user =>

      for {
        addressOpt <- applicationClient.getAddress(user.user.userID )
      } yield {

        val form = addressOpt.map { address =>
          address.outsideUk.map { outsideUk =>
            liveInUKForm.form.fill(!outsideUk)
          }.getOrElse(liveInUKForm.form)
        }.getOrElse(liveInUKForm.form)

        Ok(doYouLiveInTheUKTemplate(form))
      }
  }*/

  def presentDoYouLiveInTheUK: Action[AnyContent] = CSRSecureAppAction(EditPersonalDetailsRole) { implicit request =>
    implicit user =>
      applicationClient.getAddress(user.user.userID).map { addressOpt =>
        val form = addressOpt
          .flatMap(_.outsideUk)
          .fold(liveInUKForm.form)(outsideUk => liveInUKForm.form.fill(!outsideUk))

        Ok(doYouLiveInTheUKTemplate(form))
      }
  }

  def submitDoYouLiveInTheUK: Action[AnyContent] =
    CSRSecureAppAction(EditPersonalDetailsAndContinueRole) { implicit request =>
      implicit user =>

        liveInUKForm.form.bindFromRequest().fold(
          formWithErrors =>
            Future.successful(BadRequest(doYouLiveInTheUKTemplate(formWithErrors))),
          livesInUK => {
            val exchange = LivesInUk(user.user.userID, livesInUK)
            for {
              _ <- applicationClient.updateLivesInUk(user.user.userID, exchange)
            } yield {
              //scalastyle:off
              println("***")
              println(s"*** livesInUk = $exchange")
              println("***")
              if (livesInUK) {
                Redirect(routes.AddressController.presentFindAddress)
              }
              else {
                Redirect(routes.AddressController.presentInternationalAddress)
              }
            }
          }
        )
    }

  def presentInternationalAddress2: Action[AnyContent] = CSRSecureAppAction(EditPersonalDetailsRole) { implicit request =>
    implicit user =>
      for {
        addressOpt <- applicationClient.getAddress(user.user.userID)
      } yield {

        val form = addressOpt.map { address =>
          address.internationalAddress.map { internationalAddress =>
            internationalAddressForm.form.fill(InternationalAddressForm.InternationalAddress(internationalAddress.address, internationalAddress.country))
          }.getOrElse(internationalAddressForm.form)
        }.getOrElse(internationalAddressForm.form)

        Ok(internationalAddressTemplate(form))
      }
  }

  def presentInternationalAddress: Action[AnyContent] = CSRSecureAppAction(EditPersonalDetailsRole) { implicit request =>
    implicit user =>
      applicationClient.getAddress(user.user.userID).map { addressOpt =>
        val form = addressOpt
          .flatMap(_.internationalAddress)
          .fold(internationalAddressForm.form) { intl =>
            internationalAddressForm.form.fill(
              InternationalAddressForm.InternationalAddress(intl.address, intl.country)
            )
          }

        Ok(internationalAddressTemplate(form))
      }
  }

  def submitInternationalAddress: Action[AnyContent] =
    CSRSecureAppAction(EditPersonalDetailsAndContinueRole) { implicit request =>
      implicit user =>
        internationalAddressForm.form.bindFromRequest().fold(
          formWithErrors =>
            Future.successful(BadRequest(internationalAddressTemplate(formWithErrors))),
          internationalAddress => {
            val exchange = InternationalAddressEx(user.user.userID, internationalAddress.address, internationalAddress.country)
            for {
              _ <- applicationClient.updateInternationalAddress(user.user.userID, exchange)
            } yield {
              //scalastyle:off
              println("***")
              println(s"*** internationalAddress = $exchange")
              println("***")
              Redirect(routes.AddressController.presentReviewAddress)
            }
          }
        )
    }

  def presentFindAddress: Action[AnyContent] = CSRSecureAppAction(EditPersonalDetailsRole) { implicit request =>
    implicit user =>
//      Future.successful(Ok(doYouLiveInTheUKTemplate(liveInUKForm.form)))
      Future.successful(Ok("Find address"))
  }

//  def presentReviewAddress2: Action[AnyContent] = CSRSecureAppAction(EditPersonalDetailsRole) { implicit request =>
//    implicit user =>
//      Future.successful(Ok(reviewTemplate()))
//  }

  def presentReviewAddress: Action[AnyContent] = CSRSecureAppAction(EditPersonalDetailsRole) { implicit request =>
    implicit user =>
      applicationClient.getAddress(user.user.userID).map { addressOpt =>

        val formattedAddress = addressOpt.map { address =>
          address.outsideUk.fold("") { outsideUk =>
            if (outsideUk) {
              address.internationalAddress.fold("")(_.toString)
            } else {
              address.address.fold("")(_ => "domestic address")
            }
          }
        }.getOrElse("")

//        val page = addressOpt
//          .flatMap(_.internationalAddress)
//          .fold(internationalAddressForm.form) { intl =>
//            internationalAddressForm.form.fill(
//              InternationalAddressForm.InternationalAddress(intl.address, intl.country)
//            )
//          }

        Ok(reviewTemplate(AddressPage(formattedAddress)))
      }
  }

  def submitReviewedAddress: Action[AnyContent] = CSRSecureAppAction(EditPersonalDetailsRole) { implicit request =>
    implicit user =>
      Future.successful(Ok("Address has been reviewed"))
  }

  private def getCivilServantSchemeNamesRequiringQualifications(implicit hc: HeaderCarrier) = {
    for {
      allSchemes <- refDataClient.allSchemes
    } yield {
      allSchemes.collect { case s if !s.civilServantEligible && s.degree.isDefined => s.name }
    }
  }

  private def personalDetails(afterSubmission: OnSuccess)
                             (implicit user: CachedDataWithApp, hc: HeaderCarrier, request: Request[_]): Future[Result] = {
    implicit val now: LocalDate = LocalDate.now
    val continueToTheNextStepValue = continueToTheNextStep(afterSubmission)

    (for {
      schemesRequiringQualifications <- getCivilServantSchemeNamesRequiringQualifications
      pd <- applicationClient.getPersonalDetails(user.user.userID, user.application.applicationId)
    } yield {
      val form = formWrapper.form.fill(PersonalDetailsForm.Data(
        pd.firstName, pd.lastName, pd.preferredName,
        pd.dateOfBirth, Some(pd.outsideUk), pd.address, pd.postCode, pd.country, pd.phone,
        pd.civilServiceExperienceDetails,
        pd.edipCompleted.map(_.toString), pd.edipYear,
        pd.otherInternshipCompleted.map(_.toString), pd.otherInternshipName, pd.otherInternshipYear
      ))
      Future.successful(Ok(personalDetailsView(form, continueToTheNextStepValue, schemesRequiringQualifications)))
    }).recover {
      case _: PersonalDetailsNotFound =>
        getCivilServantSchemeNamesRequiringQualifications.map { schemesRequiringQualifications =>
          val filledForm = formWrapper.form.fill(PersonalDetailsForm.Data(
            user.user.firstName, user.user.lastName, user.user.firstName,
            DayMonthYear.emptyDate, outsideUk = None, address = Address.EmptyAddress, postCode = None, country = None, phone = None,
            civilServiceExperienceDetails = EmptyCivilServiceExperienceDetails,
            edipCompleted = None, edipYear = None,
            otherInternshipCompleted = None, otherInternshipName = None, otherInternshipYear = None
          ))
          Ok(personalDetailsView(filledForm, continueToTheNextStepValue, schemesRequiringQualifications))
        }
    }.flatMap(identity)
  }

  private def personalDetailsView(form: Form[PersonalDetailsForm.Data],
                                  continueToTheNextStep: Boolean,
                                  schemesRequiringQualifications: List[String])(
                                   implicit request: Request[_], user: Option[models.CachedData]): Html =
    if (config.enablePlayHmrcPersonalDetailsView) {
      personalDetailsTemplate(form, continueToTheNextStep, schemesRequiringQualifications)
    } else {
      views.html.application.personalDetails(form, continueToTheNextStep, schemesRequiringQualifications)
    }

  def submitPersonalDetailsAndContinue2: Action[AnyContent] =
    CSRSecureAppAction(EditPersonalDetailsAndContinueRole) { implicit request =>
      implicit user =>
        implicit val messages: Messages = request.messages
        val redirect = if (user.application.applicationRoute == ApplicationRoute.Faststream ||
          user.application.applicationRoute == ApplicationRoute.SdipFaststream) {
          Redirect(routes.SchemePreferencesController.present)
        } else {
          Redirect(routes.AssistanceDetailsController.present)
        }
        submit(formWrapper.form(LocalDate.now, ignoreFastPassValidations = false, messages), ContinueToNextStepInJourney, redirect)
    }

  def submitPersonalDetailsAndContinue: Action[AnyContent] =
    CSRSecureAppAction(EditPersonalDetailsAndContinueRole) { implicit request =>
      implicit user =>
        implicit val messages: Messages = request.messages
        val redirect = if (user.application.applicationRoute == ApplicationRoute.Faststream ||
          user.application.applicationRoute == ApplicationRoute.SdipFaststream) {
          Redirect(routes.SchemePreferencesController.present)
        } else if (user.application.applicationRoute == ApplicationRoute.Edip) {
          Redirect(routes.AssistanceDetailsController.present)
        } else {
          Redirect(routes.LocationPreferencesController.present)
        }
        submit(formWrapper.form(LocalDate.now, ignoreFastPassValidations = false, messages), ContinueToNextStepInJourney, redirect)
    }

  def submitPersonalDetails: Action[AnyContent] = CSRSecureAppAction(EditPersonalDetailsRole) { implicit request =>
    implicit user =>
      submit(formWrapper.form(LocalDate.now, ignoreFastPassValidations = true, request.messages), RedirectToTheDashboard,
        Redirect(routes.HomeController.present()).flashing(success("personalDetails.updated")))
  }

  private def continueToTheNextStep(onSuccess: OnSuccess) = onSuccess match {
    case ContinueToNextStepInJourney => true
    case RedirectToTheDashboard => false
  }

  private def submit(personalDetailsForm: Form[PersonalDetailsForm.Data], onSuccess: OnSuccess, redirectOnSuccess: Result)
                    (implicit cachedData: CachedDataWithApp, hc: HeaderCarrier, request: Request[_]) = {
    val handleFormWithErrors = (errorForm: Form[PersonalDetailsForm.Data]) => {
      getCivilServantSchemeNamesRequiringQualifications.map { schemesRequiringQualifications =>
        val isFaststream = cachedData.application.isFaststream
        val data = if (isFaststream) {
          errorForm.data.cleanupFastPassFields
        } else {
          errorForm.data
        }
        Ok(personalDetailsView(
          personalDetailsForm.bind(data), continueToTheNextStep(onSuccess), schemesRequiringQualifications)
        )
      }
    }

    val handleValidForm = (form: PersonalDetailsForm.Data) => {
      val edipCompleted = cachedData.application.edipCompleted.orElse(form.edipCompleted.map(_.toBoolean))
      val otherInternshipCompleted = form.otherInternshipCompleted.map(_.toBoolean)
      for {
        _ <- applicationClient.updatePersonalDetails(
          cachedData.application.applicationId, cachedData.user.userID,
          toExchange(form, cachedData.user.email, Some(continueToTheNextStep(onSuccess)), edipCompleted, otherInternshipCompleted)
        )
        _ <- createDefaultSchemes
        _ <- userManagementClient.updateDetails(cachedData.user.userID, form.firstName, form.lastName, Some(form.preferredName))
      } yield {
        redirectOnSuccess
      }
    }
    personalDetailsForm.bindFromRequest().fold(handleFormWithErrors, handleValidForm)
  }

  private def createDefaultSchemes(implicit cacheData: CachedDataWithApp, hc: HeaderCarrier, request: Request[_]): Future[Unit] =
    cacheData.application.applicationRoute match {
      case appRoute@(ApplicationRoute.Edip | ApplicationRoute.Sdip) =>
        for {
          _ <- schemeClient.updateSchemePreferences(SelectedSchemes(List(appRoute), orderAgreed = true,
            eligible = true))(cacheData.application.applicationId)
          _ <- secEnv.userService.refreshCachedUser(cacheData.user.userID)
        } yield ()
      case _ => Future.successful(())
    }
}

/*
trait PersonalDetailsToExchangeConverter {

  def toExchange(personalDetails: PersonalDetailsForm.Data, email: String, updateApplicationStatus: Option[Boolean],
                 edipCompleted: Option[Boolean] = None, otherInternshipCompleted: Option[Boolean] = None): GeneralDetails = {
    val pd = personalDetails.insideUk match {
      case true => personalDetails.copy(country = None)
      case false => personalDetails.copy(postCode = None)
    }
    pd.toExchange(email, updateApplicationStatus, edipCompleted, otherInternshipCompleted)
  }
}
*/
