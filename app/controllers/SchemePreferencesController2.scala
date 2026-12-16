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
import connectors.SchemeClient.SchemePreferencesNotFound
import connectors.exchange.SelectedSchemes
import connectors.exchange.referencedata.{Scheme, SchemeId}
import connectors.{ReferenceDataClient, SchemeClient}
import forms.{RankedSchemesForm, SelectedSchemesForm2}
import helpers.NotificationTypeHelper
import models.ApplicationRoute
import models.page.{RankedSchemesPage, SelectedSchemesPage}
import play.api.data.Form
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents, Request}
import play.twirl.api.Html
import security.Roles.SchemesRole
import security.SilhouetteComponent
import services.{NavigationService, SchemeRankingService}
import views.html.application.schemePreferencesV2.{SchemeCheck, SchemeRanking1, SchemeRanking2, SchemeSelection2}

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class SchemePreferencesController2 @Inject()(
                                             config: FrontendAppConfig,
                                             mcc: MessagesControllerComponents,
                                             schemeSelectionTemplate: SchemeSelection2,
                                             schemeRanking1Template: SchemeRanking1,
                                             schemeRanking2Template: SchemeRanking2,
                                             schemeCheckTemplate: SchemeCheck,
                                             val secEnv: SecurityEnvironment,
                                             val silhouetteComponent: SilhouetteComponent,
                                             val notificationTypeHelper: NotificationTypeHelper,
                                             schemeClient: SchemeClient,
                                             referenceDataClient: ReferenceDataClient,
                                             navigationService: NavigationService
                                           )(implicit val ec: ExecutionContext) extends BaseController(config, mcc) {

  import notificationTypeHelper.*

  def present: Action[AnyContent] = CSRSecureAppAction(SchemesRole) { implicit request =>
    implicit cachedData =>
      referenceDataClient.allSchemes.flatMap { schemes =>
        val page = SelectedSchemesPage(sortSchemes(schemes))
        val formObj = new SelectedSchemesForm2(schemes, cachedData.application.isSdipFaststream)
        val isCivilServant = cachedData.application.civilServiceExperienceDetails.exists(_.isCivilServant)

        schemeClient.getSchemePreferences(cachedData.application.applicationId).map { selectedSchemes =>
          Ok(schemeSelectionView(page, isCivilServant, formObj.form.fill(selectedSchemes)))
        }.recover {
          case _: SchemePreferencesNotFound =>
            Ok(schemeSelectionView(page, isCivilServant, formObj.form))
        }
      }
  }
/*
  def presentRank1: Action[AnyContent] = CSRSecureAppAction(SchemesRole) { implicit request =>
    implicit cachedData =>

        schemeClient.getSchemePreferences(cachedData.application.applicationId).map { selectedSchemes =>
          val page = RankSchemesPage(selectedSchemes.schemes)
          val formObj = new RankedSchemesForm(selectedSchemes.schemes)

          Ok(schemeRanking1Template(page, formObj.form.fill(selectedSchemes)))
        }.recover {
          case _: SchemePreferencesNotFound =>
            // TODO: fix
            Ok(schemeSelectionTemplate(page, isCivilServant, formObj.form))
        }
  }*/
/*
  def presentRank1: Action[AnyContent] = CSRSecureAppAction(SchemesRole) { implicit request =>
    implicit cachedData =>
      referenceDataClient.allSchemes.flatMap { allSchemes =>
        val formObj = new RankedSchemesForm(allSchemes.map( schemes => schemes.name).toSet)

        schemeClient.getSchemePreferences(cachedData.application.applicationId).map { selectedSchemes =>
          val page = RankedSchemesPage(selectedSchemes.schemes)
          Ok(schemeRanking1Template(page, formObj.form))
        }.recover {
          case _: SchemePreferencesNotFound =>
            Ok(schemeRanking1Template(page, formObj.form))
        }
      }
  }
*/

  private def schemeSelectionView(page: SelectedSchemesPage,
                                  isCandidateCivilServant: Boolean,
                                  form: Form[forms.SelectedSchemesForm2.SchemePreferences2])(
    implicit request: Request[_], user: Option[models.CachedData]): Html =
    if (config.enablePlayHmrcSchemeSelectionView) {
      schemeSelectionTemplate(page, isCandidateCivilServant, form)
    } else {
//      views.html.application.schemePreferences.schemeSelection(page, isCandidateCivilServant, form)
      schemeSelectionTemplate(page, isCandidateCivilServant, form)
    }

  private def sortSchemes(schemes: List[Scheme]) = {
    // Sort the schemes so HoP is last
    val HousesOfParliament = "HousesOfParliament"
    val withoutHop = schemes.filterNot(s => s.id == SchemeId(HousesOfParliament))
    val hop = schemes.filter(s => s.id == SchemeId(HousesOfParliament))
    withoutHop ++ hop
  }

  def submit: Action[AnyContent] = CSRSecureAppAction(SchemesRole) { implicit request =>
    implicit cachedData =>
      referenceDataClient.allSchemes.flatMap { schemes =>
        val isCivilServant = cachedData.application.civilServiceExperienceDetails.exists(_.isCivilServant)
        new SelectedSchemesForm2(schemes, cachedData.application.isSdipFaststream).form.bindFromRequest().fold(
          invalidForm => {
            val page = SelectedSchemesPage(sortSchemes(schemes))
            Future.successful(Ok(schemeSelectionView(page, isCivilServant, invalidForm)))
          },
          selectedSchemes => {
            val sdip = SchemeId("Sdip")
            val selectedSchemesAmended = cachedData.application.applicationRoute match {
              case ApplicationRoute.SdipFaststream if !selectedSchemes.schemes.contains(sdip.value) =>
                selectedSchemes.copy(schemes = selectedSchemes.schemes :+ sdip.value)

              case _ => selectedSchemes
            }

            //scalastyle:off
            println("***")
            println(s"*** selectedSchemesAmended=$selectedSchemesAmended")
            println("***")

            for {
              _ <- schemeClient.updateSchemePreferencesV2(selectedSchemesAmended)(cachedData.application.applicationId)
              redirect <- navigationService.navigateAfterSchemeSelection(cachedData.application.applicationId)
//              redirect <- secEnv.userService.refreshCachedUser(cachedData.user.userID).map { _ =>
//                Redirect(routes.SchemePreferencesController2.presentRank1)
//                Redirect(call)
//              }
            } yield
              redirect
          }
        )
      }
  }

  def presentRank1: Action[AnyContent] = CSRSecureAppAction(SchemesRole) { implicit request =>
    implicit cachedData =>
      for {
        allSchemes <- referenceDataClient.allSchemes
        schemes <- schemeClient
          .getSchemePreferences(cachedData.application.applicationId)
          .map(_.schemes)
          .recover {
            case _: SchemePreferencesNotFound => Nil
          }
        result <- if (schemes.size < 2) { // User cannot access this page if they have less than 2 schemes
          navigationService.unauthorised
        } else {
          val formObj = new RankedSchemesForm(allSchemes.map(_.name).toSet)
          val page = RankedSchemesPage(schemes)
          Future.successful(Ok(schemeRanking1Template(page, formObj.form)))
        }
      } yield result
  }

  def submitRank1: Action[AnyContent] = CSRSecureAppAction(SchemesRole) { implicit request =>
    implicit cachedData =>
      referenceDataClient.allSchemes.flatMap { schemes =>
        new RankedSchemesForm(schemes.map(_.id.value).toSet).form.bindFromRequest().fold(
          invalidForm => {
            //scalastyle:off
            println("***")
            println(s"*** invalid form request = ${request.body}")
            println("***")
            for {
              schemes <- schemeClient
                .getSchemePreferences(cachedData.application.applicationId)
                .map(_.schemes)
                .recover {
                  case _: SchemePreferencesNotFound => Nil
                }
            } yield {
              val page = RankedSchemesPage(schemes)
              Ok(schemeRanking1Template(page, invalidForm))
            }
          },
          validForm => {
            for {
              selectedSchemes <- schemeClient.getSchemePreferences(cachedData.application.applicationId)
              schemesWithFirstPreference = orderFirst(selectedSchemes.schemes, validForm.topRankedScheme)
              _ <- schemeClient.updateSchemePreferencesV2(
                SelectedSchemes(schemesWithFirstPreference, orderAgreed = true, eligible = true))(cachedData.application.applicationId)
              redirect <- navigationService.navigateAfterRank1(cachedData.application.applicationId)
            } yield redirect
          }
        )
      }
  }

  private def orderFirst(schemes: List[String], firstItem: String): List[String] = {
    // Split the list into 2 separate lists - one containing the firstItem and one with everything else and then join them together
    val (rankedFirst, others) = schemes.partition(_ == firstItem)
    rankedFirst ::: others
  }

/*
  def presentRank2: Action[AnyContent] = CSRSecureAppAction(SchemesRole) { implicit request =>
    implicit cachedData =>
      for {
        allSchemes <- referenceDataClient.allSchemes
        schemes <- schemeClient
          .getSchemePreferences(cachedData.application.applicationId)
          .map(_.schemes)
          .recover {
            case _: SchemePreferencesNotFound => Nil
          }
        redirect <- navigationService.unauthorised
      } yield {
        // We exclude the top ranked scheme
        val formObj = new RankedSchemesForm(allSchemes.map(_.name).drop(1).toSet)
        val page = RankedSchemesPage(schemes.drop(1))
//        Ok(schemeRanking2Template(page, formObj.form))
        redirect
      }
  }
 */

  def presentRank2: Action[AnyContent] = CSRSecureAppAction(SchemesRole) { implicit request =>
    implicit cachedData =>
      for {
        allSchemes <- referenceDataClient.allSchemes
        schemes <- schemeClient
          .getSchemePreferences(cachedData.application.applicationId)
          .map(_.schemes)
          .recover {
            case _: SchemePreferencesNotFound => Nil
          }
        result <- if (schemes.size < 3) { // User cannot access this page if they have less than 3 schemes
          navigationService.unauthorised
        } else {
          // We exclude the top ranked scheme
          val formObj = new RankedSchemesForm(allSchemes.map(_.name).drop(1).toSet)
          val page = RankedSchemesPage(schemes.drop(1))
          Future.successful(Ok(schemeRanking2Template(page, formObj.form)))
        }
      } yield result
  }

  def submitRank2: Action[AnyContent] = CSRSecureAppAction(SchemesRole) { implicit request =>
    implicit cachedData =>
      referenceDataClient.allSchemes.flatMap { schemes =>
        new RankedSchemesForm(schemes.map(_.id.value).toSet).form.bindFromRequest().fold(
          invalidForm => {
            //scalastyle:off
            println("***")
            println(s"*** invalid form request = ${request.body}")
            println("***")
            for {
              schemes <- schemeClient
                .getSchemePreferences(cachedData.application.applicationId)
                .map(_.schemes)
                .recover {
                  case _: SchemePreferencesNotFound => Nil
                }
            } yield {
              // We exclude the top ranked scheme
              val page = RankedSchemesPage(schemes.drop(1))
              Ok(schemeRanking2Template(page, invalidForm))
            }
          },
          validForm => {
            for {
              selectedSchemes <- schemeClient.getSchemePreferences(cachedData.application.applicationId)
              schemesWithFirstPreference = orderFirst(selectedSchemes.schemes.drop(1), validForm.topRankedScheme)
              _ <- schemeClient.updateSchemePreferencesV2(
                SelectedSchemes(List(selectedSchemes.schemes.head) ++ schemesWithFirstPreference, orderAgreed = true, eligible = true)
                )(cachedData.application.applicationId)
              redirect <- navigationService.navigateAfterRank2
            } yield
              redirect
          }
        )
      }
  }

  def presentCheck: Action[AnyContent] = CSRSecureAppAction(SchemesRole) { implicit request =>
    implicit cachedData =>
      for {
        schemes <- schemeClient
          .getSchemePreferences(cachedData.application.applicationId)
          .map(_.schemes)
          .recover {
            case _: SchemePreferencesNotFound => Nil
          }
        result <- if (schemes.isEmpty) { // User cannot access this page if they have not selected their schemes
          navigationService.unauthorised
        } else {
          Future.successful(Ok(schemeCheckTemplate(schemes)))
        }
      } yield result
  }

  def submitCheck: Action[AnyContent] = CSRSecureAppAction(SchemesRole) { implicit request =>
    implicit cachedData =>
      Future.successful(Redirect(routes.AssistanceDetailsController.present))
  }

/*
  def moveUp(scheme: String): Action[AnyContent] = CSRSecureAppAction(SchemesRole) { implicit request =>
    implicit cachedData =>
      val applicationId = cachedData.application.applicationId
      for {
        schemes <- schemeClient
          .getSchemePreferences(cachedData.application.applicationId)
          .map(_.schemes)
          .recover {
            case _: SchemePreferencesNotFound => Nil
          }
        // TODO: Check if the posted scheme exists in the schemes collection and redirect if it does not
        updatedSchemes = moveUp(schemes, scheme)
        _ <- schemeClient.updateSchemePreferencesV2(SelectedSchemes(updatedSchemes, orderAgreed = true, eligible = true))(applicationId)
        selectedSchemes <- schemeClient.getSchemePreferences(applicationId)
      } yield {
        extension (list: List[String])
          def ordinalOf(target: String): String =
            Vector("1st", "2nd", "3rd")(list.indexOf(target))
        val newSchemePosition = selectedSchemes.schemes.ordinalOf(scheme)
        Ok(schemeCheckTemplate(selectedSchemes.schemes, notification = Some(success(s"$scheme moved to $newSchemePosition"))))
      }
  }
 */

  def moveUp(scheme: String): Action[AnyContent] = CSRSecureAppAction(SchemesRole) { implicit request =>
    implicit cachedData =>
      val applicationId = cachedData.application.applicationId
      for {
        schemes <- schemeClient
          .getSchemePreferences(applicationId)
          .map(_.schemes)
          .recover {
            case _: SchemePreferencesNotFound => Nil
          }
        result <- if (schemes.contains(scheme)) {
          val updatedSchemes = SchemeRankingService.moveUp(schemes, scheme)
          for {
            _ <- schemeClient.updateSchemePreferencesV2(SelectedSchemes(updatedSchemes, orderAgreed = true, eligible = true))(applicationId)
            selectedSchemes <- schemeClient.getSchemePreferences(applicationId)
          } yield {
            extension (list: List[String])
              def ordinalOf(target: String): String =
                Vector("1st", "2nd", "3rd")(list.indexOf(target))

            val newSchemePosition = selectedSchemes.schemes.ordinalOf(scheme)
            Ok(schemeCheckTemplate(selectedSchemes.schemes, notification = Some(success(s"$scheme moved to $newSchemePosition"))))
          }
        } else {
          Future.successful(Ok(schemeCheckTemplate(schemes, notification = Some(danger(s"$scheme is not one of your chosen schemes")))))
        }
      } yield result
  }

  def moveDown(scheme: String): Action[AnyContent] = CSRSecureAppAction(SchemesRole) { implicit request =>
    implicit cachedData =>
      val applicationId = cachedData.application.applicationId
      for {
        schemes <- schemeClient
          .getSchemePreferences(applicationId)
          .map(_.schemes)
          .recover {
            case _: SchemePreferencesNotFound => Nil
          }
        result <- if (schemes.contains(scheme)) {
          val updatedSchemes = SchemeRankingService.moveDown(schemes, scheme)
          for {
            _ <- schemeClient.updateSchemePreferencesV2(SelectedSchemes(updatedSchemes, orderAgreed = true, eligible = true))(applicationId)
            selectedSchemes <- schemeClient.getSchemePreferences(applicationId)
          } yield {
            extension (list: List[String])
              def ordinalOf(target: String): String =
                Vector("1st", "2nd", "3rd")(list.indexOf(target))

            val newSchemePosition = selectedSchemes.schemes.ordinalOf(scheme)
            Ok(schemeCheckTemplate(selectedSchemes.schemes, notification = Some(success(s"$scheme moved to $newSchemePosition"))))
          }
        } else {
          Future.successful(Ok(schemeCheckTemplate(schemes, notification = Some(danger(s"$scheme is not one of your chosen schemes")))))
        }
      } yield result
  }
}
