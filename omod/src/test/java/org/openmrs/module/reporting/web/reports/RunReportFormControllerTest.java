/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.reporting.web.reports;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.openmrs.User;
import org.openmrs.api.context.Context;
import org.openmrs.api.context.ServiceContext;
import org.openmrs.api.context.UserContext;
import org.openmrs.module.reporting.evaluation.parameter.Parameter;
import org.openmrs.module.reporting.report.ReportRequest;
import org.openmrs.module.reporting.report.definition.ReportDefinition;
import org.openmrs.module.reporting.report.definition.service.ReportDefinitionService;
import org.openmrs.module.reporting.report.renderer.RenderingMode;
import org.openmrs.module.reporting.report.renderer.ReportRenderer;
import org.openmrs.module.reporting.report.service.ReportService;
import org.openmrs.module.reporting.web.reports.RunReportFormController.CommandObject;
import org.springframework.validation.BindException;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.Date;
import java.util.Map;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasEntry;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class RunReportFormControllerTest {

	private final RunReportFormController controller = new RunReportFormController();

	@Before
	public void setUp() {
		UserContext userContext = mock(UserContext.class);
		when(userContext.getAuthenticatedUser()).thenReturn(new User());
		Context.setUserContext(userContext);
	}

	@After
	public void tearDown() {
		Context.clearUserContext();
		ServiceContext.destroyInstance();
	}

	@Test
	public void validate_shouldNotRequireARequiredParameterThatHasAnExpressionDefault() {
		BindException errors = validate(new Parameter("endDate", "End date", Date.class, null, "${start_of_today}"));

		assertThat(errors.hasFieldErrors("userEnteredParams[endDate]"), is(false));
	}

	@Test
	public void validate_shouldRequireARequiredParameterThatHasNoDefault() {
		BindException errors = validate(new Parameter("endDate", "End date", Date.class));

		assertThat(errors.hasFieldErrors("userEnteredParams[endDate]"), is(true));
	}

	@Test
	public void validate_shouldRequireARequiredParameterWhoseDefaultTheFormFillsIn() {
		BindException errors = validate(new Parameter("label", "Label", String.class, null, "Monthly"));

		assertThat(errors.hasFieldErrors("userEnteredParams[label]"), is(true));
	}

	@Test
	public void onSubmit_shouldRunWithoutTheDefaultOfAParameterTheUserCleared() throws Exception {
		Map<String, Object> params = submit(new Parameter("label", "Label", String.class, null, "Monthly"), "");

		assertThat(params, hasEntry("label", (Object) null));
	}

	@Test
	public void onSubmit_shouldLeaveAnExpressionDefaultToTheEvaluation() throws Exception {
		Map<String, Object> params = submit(new Parameter("endDate", "End date", Date.class, null, "${start_of_today}"), "");

		assertThat(params, not(hasKey("endDate")));
	}

	@Test
	public void formBackingObject_shouldFillInADefaultButNotAnExpressionDefault() throws Exception {
		ReportDefinition reportDefinition = new ReportDefinition();
		reportDefinition.addParameter(new Parameter("endDate", "End date", Date.class, null, "${start_of_today}"));
		reportDefinition.addParameter(new Parameter("label", "Label", String.class, null, "Monthly"));
		ReportDefinitionService reportDefinitionService = mock(ReportDefinitionService.class);
		when(reportDefinitionService.getDefinitionByUuid(reportDefinition.getUuid())).thenReturn(reportDefinition);
		ServiceContext.getInstance().setService(ReportDefinitionService.class, reportDefinitionService);
		ServiceContext.getInstance().setService(ReportService.class, mock(ReportService.class));
		HttpServletRequest request = mock(HttpServletRequest.class);
		when(request.getParameter("reportId")).thenReturn(reportDefinition.getUuid());

		CommandObject command = (CommandObject) controller.formBackingObject(request);

		assertThat(command.getUserEnteredParams(), not(hasKey("endDate")));
		assertThat(command.getUserEnteredParams(), hasEntry("label", (Object) "Monthly"));
	}

	private Map<String, Object> submit(Parameter parameter, String enteredValue) throws Exception {
		ReportDefinition reportDefinition = new ReportDefinition();
		reportDefinition.addParameter(parameter);
		ReportRenderer renderer = mock(ReportRenderer.class);
		when(renderer.canRender(reportDefinition)).thenReturn(true);
		CommandObject command = spy(controller.new CommandObject());
		command.setReportDefinition(reportDefinition);
		command.getUserEnteredParams().put(parameter.getName(), enteredValue);
		doReturn(new RenderingMode(renderer, "Renderer", null, 0)).when(command).getSelectedMode();
		ReportService reportService = mock(ReportService.class);
		when(reportService.queueReport(any(ReportRequest.class))).then(returnsFirstArg());
		ServiceContext.getInstance().setService(ReportService.class, reportService);

		controller.onSubmit(mock(HttpServletRequest.class), mock(HttpServletResponse.class), command,
		    new BindException(command, "command"));

		ArgumentCaptor<ReportRequest> queued = ArgumentCaptor.forClass(ReportRequest.class);
		verify(reportService).queueReport(queued.capture());
		return queued.getValue().getReportDefinition().getParameterMappings();
	}

	private BindException validate(Parameter parameter) {
		ReportDefinition reportDefinition = new ReportDefinition();
		reportDefinition.addParameter(parameter);
		CommandObject command = controller.new CommandObject();
		command.setReportDefinition(reportDefinition);
		BindException errors = new BindException(command, "command");

		controller.validate(command, errors);

		return errors;
	}
}
