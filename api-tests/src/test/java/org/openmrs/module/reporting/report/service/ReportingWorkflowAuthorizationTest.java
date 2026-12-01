/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.reporting.report.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.api.context.Context;
import org.openmrs.module.reporting.ReportingConstants;
import org.openmrs.module.reporting.common.TestUtil;
import org.openmrs.module.reporting.dataset.definition.SqlDataSetDefinition;
import org.openmrs.module.reporting.evaluation.parameter.Mapped;
import org.openmrs.module.reporting.report.Report;
import org.openmrs.module.reporting.report.ReportProcessorConfiguration.ProcessorMode;
import org.openmrs.module.reporting.report.ReportRequest;
import org.openmrs.module.reporting.report.ReportRequest.Priority;
import org.openmrs.module.reporting.report.ReportRequest.Status;
import org.openmrs.module.reporting.report.definition.ReportDefinition;
import org.openmrs.module.reporting.report.definition.service.ReportDefinitionService;
import org.openmrs.module.reporting.report.renderer.CsvReportRenderer;
import org.openmrs.module.reporting.report.renderer.RenderingMode;
import org.openmrs.module.reporting.report.util.ReportUtil;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.assertNotAuthorized;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.authenticateWith;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.resetAuthorization;

/**
 * Replays the service calls the reporting pages and API flows make, as a user holding only the privileges
 * that role is meant to need. The per-service authorization tests check each annotation in isolation;
 * these check that the annotations of everything a flow calls fit together.
 */
public class ReportingWorkflowAuthorizationTest extends BaseModuleContextSensitiveTest {

	/** A report definition in the test dataset with CSV report designs. */
	private static final String REPORT_DEFINITION_WITH_DESIGNS = "c11f5354-9567-4cc5-b3ef-163e28873926";

	@BeforeEach
	public void setup() throws Exception {
		executeDataSet("org/openmrs/module/reporting/include/" + new TestUtil().getTestDatasetFilename("ReportTestDataset"));
	}

	@AfterEach
	public void restoreAuthorization() {
		resetAuthorization();
	}

	private ReportService rs() {
		return Context.getService(ReportService.class);
	}

	private ReportDefinitionService rds() {
		return Context.getService(ReportDefinitionService.class);
	}

	//***** RUNNING REPORTS: RUN REPORTS *****

	/** run/runReportForm.jsp: RunReportFormController.formBackingObject. */
	@Test
	public void runReportForm_shouldLoadForRunReports() {
		authenticateWith(ReportingConstants.PRIV_RUN_REPORTS);
		ReportDefinition definition = rds().getDefinitionByUuid(REPORT_DEFINITION_WITH_DESIGNS);
		assertNotNull(rs().getRenderingModes(definition));
	}

	@Test
	public void runReport_shouldRenderCsvForRunReports() {
		ReportRequest request = newCsvRequest("select count(*) from patient");
		authenticateWith(ReportingConstants.PRIV_RUN_REPORTS);
		Report report = rs().runReport(request);
		assertEquals(Status.COMPLETED, report.getRequest().getStatus(), "error was: " + report.getErrorMessage());
	}

	@Test
	public void runReport_shouldNotBeAllowedForViewReports() {
		ReportRequest request = newCsvRequest("select count(*) from patient");
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> rs().runReport(request));
	}

	//***** VIEWING REPORTS: RUN REPORTS OR VIEW REPORTS *****

	/** reports/reportHistory.jsp: ReportHistoryController.showReportHistory. */
	@Test
	public void reportHistory_shouldLoadForViewReports() {
		completedReport();
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS);
		for (ReportRequest request : rs().getReportRequests(null, null, null, Status.COMPLETED, Status.SAVED,
		    Status.FAILED)) {
			assertNotNull(rs().getRenderingModes(request.getReportDefinition().getParameterizable()));
		}
	}

	/** reports/reportHistoryOpen.jsp, then ReportHistoryController.viewReport to download the output. */
	@Test
	public void openAndDownloadFromHistory_shouldWorkForViewReports() {
		String uuid = completedReport();
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS);
		openFromHistory(uuid);
		ReportRequest request = rs().getReportRequestByUuid(uuid);
		assertNotNull(request.getRenderingMode().getRenderer().getFilename(request));
		assertNotNull(rs().loadRenderedOutput(request));
	}

	@Test
	public void openAndDownloadFromHistory_shouldWorkForRunReports() {
		String uuid = completedReport();
		authenticateWith(ReportingConstants.PRIV_RUN_REPORTS);
		openFromHistory(uuid);
		ReportRequest request = rs().getReportRequestByUuid(uuid);
		assertNotNull(request.getRenderingMode().getRenderer().getFilename(request));
		assertNotNull(rs().loadRenderedOutput(request));
	}

	/** Opening a failed report shows its error, which viewers may see. */
	@Test
	public void openFailedReportFromHistory_shouldShowErrorForViewReports() {
		String uuid = failedReport();
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS);
		openFromHistory(uuid);
		assertNotNull(rs().loadReportError(rs().getReportRequestByUuid(uuid)));
	}

	/** The dashboard's in-progress list links queued reports to reports/reportHistoryOpen.jsp. */
	@Test
	public void openQueuedReportFromHistory_shouldWorkForViewReports() {
		String uuid = rs().queueReport(newCsvRequest("select count(*) from patient")).getUuid();
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS);
		openFromHistory(uuid);
	}

	/** Logs are for those running reports, not viewing them. */
	@Test
	public void logs_shouldNotBeAvailableForViewReports() {
		ReportRequest request = rs().queueReport(newCsvRequest("select count(*) from patient"));
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> rs().loadReportLog(request));
		assertNotAuthorized(() -> rs().getReportLogFile(request));
		assertNotAuthorized(() -> rs().getReportLogFile(request.getUuid()));
	}

	/** The service calls ReportHistoryController.openFromHistory makes. */
	private void openFromHistory(String uuid) {
		ReportRequest request = rs().getReportRequestByUuid(uuid);
		assertNotNull(rs().getRenderingModes(request.getReportDefinition().getParameterizable()));
		if (request.getStatus() == Status.REQUESTED) {
			assertNotNull(rs().getPositionInQueue(request));
		}
		if (request.getStatus() == Status.FAILED) {
			rs().loadReportError(request);
		}
		assertNotNull(ReportUtil.getAvailableReportProcessorConfigurations(request, ProcessorMode.values()));
	}

	//***** ADMINISTRATION PAGES *****

	/** reports/manageScheduledReports.jsp requires Manage Scheduled Report Tasks. */
	@Test
	public void manageScheduledReports_shouldLoadForManageScheduledReportTasksAndRunReports() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_SCHEDULED_REPORT_TASKS, ReportingConstants.PRIV_RUN_REPORTS);
		for (ReportRequest request : rs().getReportRequests(null, null, null, Status.SCHEDULED,
		    Status.SCHEDULE_COMPLETED)) {
			rs().getRenderingModes(request.getReportDefinition().getParameterizable());
		}
	}

	/** reports/manageReportProcessors.jsp requires Manage Report Designs. */
	@Test
	public void manageReportProcessors_shouldLoadForManageReportDesignsAndRunReports() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DESIGNS, ReportingConstants.PRIV_RUN_REPORTS);
		assertNotNull(rs().getAllReportProcessorConfigurations(false));
	}

	//***** DELETING *****

	/** reports/reportHistory.jsp's delete action: ReportHistoryController.deleteReportRequest. */
	@Test
	public void deleteFromHistory_shouldWorkForDeleteReportsAndViewReports() {
		String uuid = completedReport();
		authenticateWith(ReportingConstants.PRIV_DELETE_REPORTS, ReportingConstants.PRIV_VIEW_REPORTS);
		rs().purgeReportRequest(rs().getReportRequestByUuid(uuid));
		assertNull(rs().getReportRequestByUuid(uuid));
	}

	/** reports/manageReports.jsp's delete action: ManageReportsController.deleteReportDefinition. */
	@Test
	public void deleteReportDefinition_shouldWorkForDeleteReportsAndManageReportDefinitions() {
		authenticateWith(ReportingConstants.PRIV_DELETE_REPORTS, ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS,
		    ReportingConstants.PRIV_VIEW_REPORTS);
		rds().purgeDefinition(rds().getDefinitionByUuid(REPORT_DEFINITION_WITH_DESIGNS));
		assertNull(rds().getDefinitionByUuid(REPORT_DEFINITION_WITH_DESIGNS));
	}

	@Test
	public void deleteReportDefinition_shouldNotBeAllowedForManageReportDefinitionsAlone() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_VIEW_REPORTS);
		ReportDefinition definition = rds().getDefinitionByUuid(REPORT_DEFINITION_WITH_DESIGNS);
		assertNotAuthorized(() -> rds().purgeDefinition(definition));
	}

	//***** HELPERS *****

	/** Runs a report as the superuser and returns its request's uuid. */
	private String completedReport() {
		Report report = rs().runReport(newCsvRequest("select count(*) from patient"));
		assertEquals(Status.COMPLETED, report.getRequest().getStatus());
		return report.getRequest().getUuid();
	}

	/** Runs a report that fails as the superuser and returns its request's uuid. */
	private String failedReport() {
		Report report = rs().runReport(newCsvRequest("select * from no_such_table"));
		assertEquals(Status.FAILED, report.getRequest().getStatus());
		return report.getRequest().getUuid();
	}

	/** Must be called before authenticating as a restricted user. */
	private ReportRequest newCsvRequest(String sql) {
		ReportDefinition definition = new ReportDefinition();
		definition.setName("Workflow authorization test report");
		SqlDataSetDefinition dsd = new SqlDataSetDefinition();
		dsd.setSqlQuery(sql);
		definition.addDataSetDefinition("patients", dsd, null);
		rds().saveDefinition(definition);
		RenderingMode mode = new RenderingMode(new CsvReportRenderer(), "CSV", null, 100);
		return new ReportRequest(new Mapped<>(definition, null), null, mode, Priority.NORMAL, null);
	}
}
