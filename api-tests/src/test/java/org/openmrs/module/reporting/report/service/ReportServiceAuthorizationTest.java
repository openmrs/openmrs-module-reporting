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
import org.openmrs.annotation.Authorized;
import org.openmrs.api.context.Context;
import org.openmrs.module.reporting.ReportingConstants;
import org.openmrs.module.reporting.common.TestUtil;
import org.openmrs.module.reporting.dataset.definition.SqlDataSetDefinition;
import org.openmrs.module.reporting.evaluation.parameter.Mapped;
import org.openmrs.module.reporting.report.Report;
import org.openmrs.module.reporting.report.ReportDesign;
import org.openmrs.module.reporting.report.ReportProcessorConfiguration;
import org.openmrs.module.reporting.report.ReportRequest;
import org.openmrs.module.reporting.report.ReportRequest.Priority;
import org.openmrs.module.reporting.report.ReportRequest.Status;
import org.openmrs.module.reporting.report.definition.ReportDefinition;
import org.openmrs.module.reporting.report.definition.service.ReportDefinitionService;
import org.openmrs.module.reporting.report.processor.LoggingReportProcessor;
import org.openmrs.module.reporting.report.renderer.RenderingMode;
import org.openmrs.module.reporting.report.renderer.TsvReportRenderer;
import org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.assertNotAuthorized;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.authenticateWith;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.resetAuthorization;

/**
 * Verifies that the {@link Authorized} annotations on {@link ReportService} are actually enforced by
 * the OpenMRS authorization advice. See {@link ReportingAuthorizationTestUtils} for how the restricted
 * test user each test runs as is built.
 */
public class ReportServiceAuthorizationTest extends BaseModuleContextSensitiveTest {

	protected static final String XML_DATASET_PATH = "org/openmrs/module/reporting/include/";

	protected static final String XML_REPORT_TEST_DATASET = "ReportTestDataset";

	private static final String REPORT_DEFINITION_UUID = "c11f5354-9567-4cc5-b3ef-163e28873926";

	/**
	 * Everything an @Authorized annotation on this service is allowed to name: the module's own privileges
	 * plus the two core privileges the service relies on, "View Reports" and "Delete Reports". These are
	 * also exactly the privileges withheld from the restricted test user.
	 */
	private static final Set<String> GRANTABLE_PRIVILEGES = ReportingAuthorizationTestUtils.REPORTING_PRIVILEGES;

	@BeforeEach
	public void setup() throws Exception {
		executeDataSet(XML_DATASET_PATH + new TestUtil().getTestDatasetFilename(XML_REPORT_TEST_DATASET));
	}

	@AfterEach
	public void restoreAuthorization() {
		resetAuthorization();
	}

	private ReportService getReportService() {
		return Context.getService(ReportService.class);
	}

	//***** METADATA COVERAGE *****

	/**
	 * Guards against new service methods being added without any privilege requirement at all.
	 */
	@Test
	public void everyReportServiceMethodShouldDeclareRequiredPrivileges() {
		List<String> unannotated = new ArrayList<String>();
		for (Method method : ReportService.class.getDeclaredMethods()) {
			Authorized authorized = method.getAnnotation(Authorized.class);
			if (authorized == null || authorized.value().length == 0) {
				unannotated.add(method.getName());
			}
		}
		assertTrue(unannotated.isEmpty(), "ReportService methods without @Authorized privileges: " + unannotated);
	}

	/**
	 * Every privilege named in an @Authorized annotation must be one that actually exists, otherwise the
	 * annotation guards against a privilege no administrator can grant.
	 */
	@Test
	public void everyDeclaredPrivilegeShouldBeAReportingPrivilege() {
		List<String> unknown = new ArrayList<String>();
		for (Method method : ReportService.class.getDeclaredMethods()) {
			Authorized authorized = method.getAnnotation(Authorized.class);
			if (authorized != null) {
				for (String privilege : authorized.value()) {
					if (!GRANTABLE_PRIVILEGES.contains(privilege)) {
						unknown.add(method.getName() + " -> " + privilege);
					}
				}
			}
		}
		assertTrue(unknown.isEmpty(), "@Authorized privileges that are neither this module's nor core's: " + unknown);
	}

	/**
	 * "View Reports" is the view-only privilege: holding it alone must never be enough to create, modify or
	 * delete anything.
	 */
	@Test
	public void viewReportsShouldNeverBeAcceptedByAWriteMethod() {
		List<String> offenders = new ArrayList<String>();
		for (Method method : ReportService.class.getDeclaredMethods()) {
			Authorized authorized = method.getAnnotation(Authorized.class);
			if (authorized == null || authorized.requireAll()
			        || !Arrays.asList(authorized.value()).contains(ReportingConstants.PRIV_VIEW_REPORTS)) {
				continue;
			}
			String name = method.getName();
			if (name.startsWith("save") || name.startsWith("purge") || name.startsWith("delete")
			        || name.startsWith("run") || name.startsWith("queue") || name.startsWith("process")
			        || name.startsWith("log") || name.startsWith("persist")) {
				offenders.add(name);
			}
		}
		assertTrue(offenders.isEmpty(), "write methods must not accept View Reports: " + offenders);
	}

	//***** READS: RUN REPORTS OR VIEW REPORTS *****

	@Test
	public void getReportRequests_shouldBeAllowedForRunReports() {
		authenticateWith(ReportingConstants.PRIV_RUN_REPORTS);
		assertNotNull(getReportService().getReportRequests(null, null, null));
	}

	@Test
	public void getReportRequests_shouldBeAllowedForViewReports() {
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotNull(getReportService().getReportRequests(null, null, null));
	}

	@Test
	public void getReportRequests_shouldRequireRunOrViewReports() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORTS, ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS,
		    ReportingConstants.PRIV_MANAGE_REPORT_DESIGNS, ReportingConstants.PRIV_MANAGE_SCHEDULED_REPORT_TASKS,
		    ReportingConstants.PRIV_DELETE_REPORTS);
		assertNotAuthorized(() -> getReportService().getReportRequests(null, null, null));
	}

	@Test
	public void getRenderingModes_shouldBeAllowedForRunReports() {
		authenticateWith(ReportingConstants.PRIV_RUN_REPORTS);
		assertNotNull(getReportService().getRenderingModes(new ReportDefinition()));
	}

	@Test
	public void getRenderingModes_shouldBeAllowedForViewReports() {
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotNull(getReportService().getRenderingModes(new ReportDefinition()));
	}

	@Test
	public void getRenderingModes_shouldRequireRunOrViewReports() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORTS);
		assertNotAuthorized(() -> getReportService().getRenderingModes(new ReportDefinition()));
	}

	@Test
	public void getAllReportDesigns_shouldBeAllowedForRunReports() {
		authenticateWith(ReportingConstants.PRIV_RUN_REPORTS);
		assertNotNull(getReportService().getAllReportDesigns(true));
	}

	@Test
	public void getAllReportDesigns_shouldBeAllowedForViewReports() {
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotNull(getReportService().getAllReportDesigns(true));
	}

	@Test
	public void getAllReportDesigns_shouldRequireRunOrViewReports() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DESIGNS);
		assertNotAuthorized(() -> getReportService().getAllReportDesigns(true));
	}

	@Test
	public void getAllReportProcessorConfigurations_shouldBeAllowedForViewReports() {
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotNull(getReportService().getAllReportProcessorConfigurations(true));
	}

	@Test
	public void getAllReportProcessorConfigurations_shouldRequireRunOrViewReports() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DESIGNS, ReportingConstants.PRIV_MANAGE_REPORTS);
		assertNotAuthorized(() -> getReportService().getAllReportProcessorConfigurations(true));
	}

	@Test
	public void loadReportError_shouldBeAllowedForViewReports() {
		ReportRequest request = newReportRequest();
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS);
		// a request that was never run has no error, but the call must not be rejected
		assertNull(getReportService().loadReportError(request));
	}

	//***** RUN-ONLY READS *****

	@Test
	public void loadReportLog_shouldBeAllowedForRunReports() {
		ReportRequest request = newReportRequest();
		authenticateWith(ReportingConstants.PRIV_RUN_REPORTS);
		// a request that was never run has no log file, but the call must not be rejected
		getReportService().loadReportLog(request);
	}

	@Test
	public void loadReportLog_shouldNotBeAllowedForViewReports() {
		ReportRequest request = newReportRequest();
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS, ReportingConstants.PRIV_MANAGE_REPORT_DESIGNS,
		    ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS);
		assertNotAuthorized(() -> getReportService().loadReportLog(request));
	}

	//***** RUNNING REPORTS *****

	@Test
	public void runReport_shouldRequireRunReports() {
		final ReportRequest request = newReportRequest();
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS, ReportingConstants.PRIV_MANAGE_REPORTS,
		    ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_MANAGE_REPORT_DESIGNS);
		assertNotAuthorized(() -> getReportService().runReport(request));
	}

	/** Rendering a delimited-text report looks up its design, so this also covers the design reads. */
	@Test
	public void runReport_shouldEvaluateAndRenderForRunReports() {
		ReportRequest request = newReportRequest();
		authenticateWith(ReportingConstants.PRIV_RUN_REPORTS);
		Report report = getReportService().runReport(request);
		assertEquals(Status.COMPLETED, report.getRequest().getStatus(), "error was: " + report.getErrorMessage());
		assertNotNull(report.getRenderedOutput());
	}

	@Test
	public void queueReport_shouldRequireRunReports() {
		final ReportRequest request = newReportRequest();
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS, ReportingConstants.PRIV_MANAGE_REPORTS);
		assertNotAuthorized(() -> getReportService().queueReport(request));
	}

	@Test
	public void queueReport_shouldBeAllowedForRunReports() {
		ReportRequest request = newReportRequest();
		authenticateWith(ReportingConstants.PRIV_RUN_REPORTS);
		assertNotNull(getReportService().queueReport(request).getId());
	}

	@Test
	public void saveReport_shouldNotBeAllowedForViewReports() {
		final ReportRequest request = newReportRequest();
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> getReportService().saveReport(new Report(request), "should not be permitted"));
	}

	@Test
	public void saveReport_shouldBeAllowedForRunReports() {
		ReportRequest request = getReportService().queueReport(newReportRequest());
		authenticateWith(ReportingConstants.PRIV_RUN_REPORTS);
		Report saved = getReportService().saveReport(new Report(request), "saved by authorization test");
		assertEquals(Status.SAVED, saved.getRequest().getStatus());
	}

	//***** REPORT DESIGNS *****

	@Test
	public void saveReportDesign_shouldRequireManageReportDesigns() {
		authenticateWith(ReportingConstants.PRIV_RUN_REPORTS, ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> getReportService().saveReportDesign(newReportDesign()));
	}

	@Test
	public void saveReportDesign_shouldBeAllowedForManageReportDesigns() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DESIGNS);
		assertNotNull(getReportService().saveReportDesign(newReportDesign()).getId());
	}

	@Test
	public void purgeReportDesign_shouldRequireDeleteReports() {
		ReportDesign design = getReportService().saveReportDesign(newReportDesign());
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DESIGNS, ReportingConstants.PRIV_RUN_REPORTS);
		assertNotAuthorized(() -> getReportService().purgeReportDesign(design));
	}

	@Test
	public void purgeReportDesign_shouldRequireManageReportDesigns() {
		ReportDesign design = getReportService().saveReportDesign(newReportDesign());
		authenticateWith(ReportingConstants.PRIV_DELETE_REPORTS, ReportingConstants.PRIV_RUN_REPORTS);
		assertNotAuthorized(() -> getReportService().purgeReportDesign(design));
	}

	@Test
	public void purgeReportDesign_shouldBeAllowedForDeleteReportsAndManageReportDesigns() {
		ReportDesign design = getReportService().saveReportDesign(newReportDesign());
		authenticateWith(ReportingConstants.PRIV_DELETE_REPORTS, ReportingConstants.PRIV_MANAGE_REPORT_DESIGNS);
		getReportService().purgeReportDesign(design);
		Context.addProxyPrivilege(ReportingConstants.PRIV_VIEW_REPORTS);
		try {
			assertNull(getReportService().getReportDesignByUuid(design.getUuid()));
		}
		finally {
			Context.removeProxyPrivilege(ReportingConstants.PRIV_VIEW_REPORTS);
		}
	}

	@Test
	public void purgeReportDesignsForReportDefinition_shouldRequireDeleteReports() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_MANAGE_REPORT_DESIGNS,
		    ReportingConstants.PRIV_MANAGE_REPORTS);
		assertNotAuthorized(() -> getReportService().purgeReportDesignsForReportDefinition(REPORT_DEFINITION_UUID));
	}

	@Test
	public void purgeReportDesignsForReportDefinition_shouldRequireManageReportDefinitions() {
		authenticateWith(ReportingConstants.PRIV_DELETE_REPORTS, ReportingConstants.PRIV_MANAGE_REPORT_DESIGNS);
		assertNotAuthorized(() -> getReportService().purgeReportDesignsForReportDefinition(REPORT_DEFINITION_UUID));
	}

	@Test
	public void purgeReportDesignsForReportDefinition_shouldBeAllowedForDeleteReportsAndManageReportDefinitions() {
		authenticateWith(ReportingConstants.PRIV_DELETE_REPORTS, ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS);
		getReportService().purgeReportDesignsForReportDefinition(REPORT_DEFINITION_UUID);
	}

	//***** DELETING REPORT REQUESTS *****

	@Test
	public void purgeReportRequest_shouldNotBeAllowedForViewReports() {
		ReportRequest request = getReportService().queueReport(newReportRequest());
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> getReportService().purgeReportRequest(request));
	}

	@Test
	public void purgeReportRequest_shouldRequireDeleteReports() {
		ReportRequest request = getReportService().queueReport(newReportRequest());
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORTS, ReportingConstants.PRIV_RUN_REPORTS);
		assertNotAuthorized(() -> getReportService().purgeReportRequest(request));
	}

	@Test
	public void purgeReportRequest_shouldBeAllowedForDeleteReports() {
		ReportRequest request = getReportService().queueReport(newReportRequest());
		authenticateWith(ReportingConstants.PRIV_DELETE_REPORTS);
		getReportService().purgeReportRequest(request);
	}

	@Test
	public void purgeReportRequestsForReportDefinition_shouldRequireDeleteReports() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORTS, ReportingConstants.PRIV_MANAGE_REPORT_DESIGNS);
		assertNotAuthorized(() -> getReportService().purgeReportRequestsForReportDefinition(REPORT_DEFINITION_UUID));
	}

	@Test
	public void purgeReportRequestsForReportDefinition_shouldBeAllowedForDeleteReports() {
		authenticateWith(ReportingConstants.PRIV_DELETE_REPORTS);
		getReportService().purgeReportRequestsForReportDefinition(REPORT_DEFINITION_UUID);
	}

	@Test
	public void deleteOldReportRequests_shouldRequireDeleteReports() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORTS, ReportingConstants.PRIV_RUN_REPORTS);
		assertNotAuthorized(() -> getReportService().deleteOldReportRequests());
	}

	@Test
	public void deleteOldReportRequests_shouldBeAllowedForDeleteReports() {
		// it finds the old requests through getReportRequests, so it also needs one of the read privileges
		authenticateWith(ReportingConstants.PRIV_DELETE_REPORTS, ReportingConstants.PRIV_VIEW_REPORTS);
		getReportService().deleteOldReportRequests();
	}

	//***** REPORT PROCESSOR CONFIGURATIONS *****

	@Test
	public void saveReportProcessorConfiguration_shouldRequireManageReportDesigns() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORTS, ReportingConstants.PRIV_RUN_REPORTS,
		    ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> getReportService().saveReportProcessorConfiguration(newProcessorConfiguration()));
	}

	@Test
	public void saveReportProcessorConfiguration_shouldBeAllowedForManageReportDesigns() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DESIGNS);
		assertNotNull(getReportService().saveReportProcessorConfiguration(newProcessorConfiguration()).getId());
	}

	@Test
	public void purgeReportProcessorConfiguration_shouldRequireDeleteReports() {
		ReportProcessorConfiguration config = getReportService().getReportProcessorConfiguration(1);
		assertNotNull(config);
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DESIGNS, ReportingConstants.PRIV_MANAGE_REPORTS,
		    ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> getReportService().purgeReportProcessorConfiguration(config));
	}

	@Test
	public void purgeReportProcessorConfiguration_shouldRequireManageReportDesigns() {
		ReportProcessorConfiguration config = getReportService().getReportProcessorConfiguration(1);
		assertNotNull(config);
		authenticateWith(ReportingConstants.PRIV_DELETE_REPORTS, ReportingConstants.PRIV_MANAGE_REPORTS,
		    ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> getReportService().purgeReportProcessorConfiguration(config));
	}

	@Test
	public void purgeReportProcessorConfiguration_shouldBeAllowedForDeleteReportsAndManageReportDesigns() {
		ReportProcessorConfiguration config = getReportService().saveReportProcessorConfiguration(
		    newProcessorConfiguration());
		authenticateWith(ReportingConstants.PRIV_DELETE_REPORTS, ReportingConstants.PRIV_MANAGE_REPORT_DESIGNS);
		getReportService().purgeReportProcessorConfiguration(config);
		Context.addProxyPrivilege(ReportingConstants.PRIV_VIEW_REPORTS);
		try {
			assertNull(getReportService().getReportProcessorConfigurationByUuid(config.getUuid()));
		}
		finally {
			Context.removeProxyPrivilege(ReportingConstants.PRIV_VIEW_REPORTS);
		}
	}

	//***** HELPERS *****

	private ReportDesign newReportDesign() {
		ReportDefinition definition = new ReportDefinition();
		definition.setName("Authorization test report");
		ReportDesign design = new ReportDesign();
		design.setName("Authorization test design");
		design.setReportDefinition(definition);
		design.setRendererType(TsvReportRenderer.class);
		return design;
	}

	private ReportProcessorConfiguration newProcessorConfiguration() {
		ReportProcessorConfiguration c = new ReportProcessorConfiguration();
		c.setName("Authorization test processor");
		c.setProcessorType(LoggingReportProcessor.class.getName());
		return c;
	}

	/**
	 * Builds a report request against a saved report definition. This must be called before
	 * authenticating as a restricted user, so that the setup itself is performed as the superuser.
	 */
	private ReportRequest newReportRequest() {
		ReportDefinition definition = new ReportDefinition();
		definition.setName("Authorization test report");
		SqlDataSetDefinition dsd = new SqlDataSetDefinition();
		dsd.setSqlQuery("select count(*) from patient");
		definition.addDataSetDefinition("patients", dsd, null);
		Context.getService(ReportDefinitionService.class).saveDefinition(definition);

		RenderingMode mode = new RenderingMode(new TsvReportRenderer(), "TSV", null, 100);
		return new ReportRequest(new Mapped<>(definition, null), null, mode, Priority.NORMAL, null);
	}

}
