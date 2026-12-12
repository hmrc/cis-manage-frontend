/*
 * Copyright 2025 HM Revenue & Customs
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

package navigation

import javax.inject.{Inject, Singleton}
import play.api.Logging
import play.api.mvc.Call
import controllers.routes
import pages.*
import models.*
import pages.clientdetails.{ChangeClientReferencePage, RemoveClientYesNoPage}

@Singleton
class Navigator @Inject() () extends Logging {

  private val normalRoutes: Page => UserAnswers => Call = {
    case page: RemoveClientYesNoPage  =>
      userAnswers => navigatorFromRemoveClientYesNoPage(page, userAnswers)
    case _: ChangeClientReferencePage =>
      _ => controllers.clientdetails.routes.ClientRefUpdateConfirmationController.onPageLoad()
    case _                            =>
      _ => routes.IndexController.onPageLoad()
  }

  private val checkRouteMap: Page => UserAnswers => Call = { case _ =>
    _ => routes.CheckYourAnswersController.onPageLoad()
  }

  def nextPage(page: Page, mode: Mode, userAnswers: UserAnswers): Call = mode match {
    case NormalMode =>
      normalRoutes(page)(userAnswers)
    case CheckMode  =>
      checkRouteMap(page)(userAnswers)
  }

  private def navigatorFromRemoveClientYesNoPage(page: RemoveClientYesNoPage, userAnswers: UserAnswers): Call =
    userAnswers.get(page) match {
      case Some(true)  => controllers.clientdetails.routes.ClientRemovedController.onPageLoad()
      case Some(false) => controllers.agent.routes.AgentLandingController.onPageLoad(page.uniqueId)
      case _           =>
        logger.error("[Navigator][navigatorFromRemoveClientYesNoPage] - RemoveClientYesNoPage missing")
        controllers.routes.JourneyRecoveryController.onPageLoad(instanceId = Some(page.uniqueId))
    }
}
