/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.reporting.report.definition.service;


import org.junit.Test;
import org.openmrs.api.context.Context;
import org.openmrs.module.reporting.dataset.definition.SqlDataSetDefinition;
import org.openmrs.module.reporting.evaluation.EvaluationContext;
import org.openmrs.module.reporting.evaluation.EvaluationException;
import org.openmrs.module.reporting.evaluation.parameter.Parameter;
import org.openmrs.module.reporting.evaluation.parameter.ParameterException;
import org.openmrs.module.reporting.evaluation.parameter.ParameterizableUtil;
import org.openmrs.module.reporting.report.ReportData;
import org.openmrs.module.reporting.report.ReportRequest.Status;
import org.openmrs.module.reporting.report.definition.ReportDefinition;
import org.openmrs.module.reporting.report.service.ReportService;
import org.openmrs.test.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

import java.text.SimpleDateFormat;
import java.util.Date;


import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThat;
import static org.junit.Assert.fail;

public class ReportDefinitionServiceImplTest extends BaseModuleContextSensitiveTest {
	
	@Autowired
	private ReportDefinitionService reportDefinitionService;
	
	@Autowired
	private ReportService reportService;
	
	/**
	 * @see ReportDefinitionServiceImpl#purgeDefinition(ReportDefinition)
	 * @verifies purge report designs
	 */
	@Test
	public void purgeDefinition_shouldPurgeReportDesigns() throws Exception {
		executeDataSet("org/openmrs/module/reporting/include/ReportDefinitionServiceImplTest.xml");
		assertThat(reportService.getReportDesign(3), notNullValue());
		assertThat(reportService.getReportDesign(4), notNullValue());
		Context.clearSession();

    	ReportDefinition definition = reportDefinitionService.getDefinition(80);
    	reportDefinitionService.purgeDefinition(definition);
	    
		assertThat(reportService.getReportDesign(3), nullValue());
		assertThat(reportService.getReportDesign(4), nullValue());
	}

	/**
	 * @see ReportDefinitionServiceImpl#purgeDefinition(String)
	 * @verifies purge report definition by uuid and associated report designs and requests
	 */
	@Test
	public void purgeDefinition_shouldPurgeDesignsAndRequestsAndDefinition() throws Exception {
		executeDataSet("org/openmrs/module/reporting/include/ReportDefinitionServiceImplTest.xml");
		assertNotNull(reportService.getReportDesignByUuid("d7a82b63-1066-4c1d-9b43-b405851fc467"));
		assertNotNull(reportService.getReportDesignByUuid("e7a82b63-1066-4c1d-9b43-b405851fc467"));
		assertNotNull(reportService.getReportRequestByUuid("h8a82b63-1066-4c1d-9b43-b405851fc467"));
		assertNotNull(reportService.getReportRequestByUuid("b0a82b63-1066-4c1d-9b43-b405851fc467"));
		Context.clearSession();

		reportDefinitionService.purgeDefinition("c11f5354-9567-4cc5-b3ef-163e28873926");

		assertNull(reportService.getReportDesignByUuid("d7a82b63-1066-4c1d-9b43-b405851fc467"));
		assertNull(reportService.getReportDesignByUuid("e7a82b63-1066-4c1d-9b43-b405851fc467"));
		assertNull(reportService.getReportRequestByUuid("h8a82b63-1066-4c1d-9b43-b405851fc467"));
		assertNull(reportService.getReportRequestByUuid("b0a82b63-1066-4c1d-9b43-b405851fc467"));
		assertNull(reportDefinitionService.getDefinitionByUuid("c11f5354-9567-4cc5-b3ef-163e28873926"));
	}

	/**
	 * The purge deletes requests in bulk, leaving any already loaded in the session; they must not be written
	 * back when the session is flushed.
	 */
	@Test
	public void purgeDefinition_shouldPurgeRequestsAlreadyLoadedInTheSession() throws Exception {
		executeDataSet("org/openmrs/module/reporting/include/ReportDefinitionServiceImplTest.xml");
		Context.clearSession();
		ReportDefinition definition = reportDefinitionService.getDefinitionByUuid("c11f5354-9567-4cc5-b3ef-163e28873926");
		assertThat(reportService.getReportRequests(definition, null, null, (Status[]) null), hasSize(2));

		reportDefinitionService.purgeDefinition(definition);
		Context.flushSession();
		Context.clearSession();

		assertNull(reportService.getReportRequestByUuid("h8a82b63-1066-4c1d-9b43-b405851fc467"));
		assertNull(reportService.getReportRequestByUuid("b0a82b63-1066-4c1d-9b43-b405851fc467"));
	}

	private static final String DATA_SET = "persons";

	private static Date ymd(String date) throws Exception {
		return new SimpleDateFormat("yyyy-MM-dd").parse(date);
	}

	private ReportDefinition reportWithDefaults(Object startDateDefault, Object endDateDefault) {
		ReportDefinition rd = new ReportDefinition();
		rd.addParameter(new Parameter("startDate", "Start", Date.class, null, startDateDefault));
		rd.addParameter(new Parameter("endDate", "End", Date.class, null, endDateDefault));
		SqlDataSetDefinition dsd = new SqlDataSetDefinition(DATA_SET, null,
		        "select person_id from person where birthdate between :startDate and :endDate");
		dsd.addParameter(new Parameter("startDate", "Start", Date.class));
		dsd.addParameter(new Parameter("endDate", "End", Date.class));
		rd.addDataSetDefinition(DATA_SET, dsd,
		    ParameterizableUtil.createParameterMappings("startDate=${startDate},endDate=${endDate}"));
		return rd;
	}

	private static Object dataSetValue(ReportData data, String parameterName) {
		return data.getDataSets().get(DATA_SET).getContext().getParameterValue(parameterName);
	}

	@Test
	public void evaluate_shouldGiveAParameterWithNoValueItsExpressionDefaultAsOfTheEvaluationDate() throws Exception {
		ReportDefinition rd = reportWithDefaults("${endDate-364d}", "${start_of_today}");
		EvaluationContext context = new EvaluationContext(ymd("2026-12-18"));

		ReportData data = reportDefinitionService.evaluate(rd, context);

		assertThat(dataSetValue(data, "endDate"), is((Object) ymd("2026-12-18")));
		assertThat(dataSetValue(data, "startDate"), is((Object) ymd("2025-12-19")));
		assertThat(data.getContext().getParameterValue("endDate"), is((Object) ymd("2026-12-18")));
		assertThat(context.containsParameter("endDate"), is(false));
	}

	@Test
	public void evaluate_shouldGiveAParameterSuppliedAsNullItsDefault() throws Exception {
		ReportDefinition rd = reportWithDefaults("${endDate-364d}", "${start_of_today}");
		EvaluationContext context = new EvaluationContext(ymd("2026-12-18"));
		context.addParameterValue("startDate", null);
		context.addParameterValue("endDate", null);

		ReportData data = reportDefinitionService.evaluate(rd, context);

		assertThat(dataSetValue(data, "endDate"), is((Object) ymd("2026-12-18")));
		assertThat(dataSetValue(data, "startDate"), is((Object) ymd("2025-12-19")));
	}

	@Test
	public void evaluate_shouldGiveAParameterWithNoValueItsFixedDefault() throws Exception {
		ReportDefinition rd = reportWithDefaults(ymd("2020-01-01"), ymd("2020-12-31"));

		ReportData data = reportDefinitionService.evaluate(rd, new EvaluationContext(ymd("2026-12-18")));

		assertThat(dataSetValue(data, "startDate"), is((Object) ymd("2020-01-01")));
		assertThat(dataSetValue(data, "endDate"), is((Object) ymd("2020-12-31")));
	}

	@Test
	public void evaluate_shouldEvaluateADefaultThatFormatsAnotherParameterAfterThatParametersDefault() throws Exception {
		ReportDefinition rd = new ReportDefinition();
		rd.addParameter(new Parameter("label", "Label", String.class, null, "${endDate|yyyy-MM-dd}"));
		rd.addParameter(new Parameter("endDate", "End", Date.class, null, "${start_of_today}"));

		ReportData data = reportDefinitionService.evaluate(rd, new EvaluationContext(ymd("2026-12-18")));

		assertThat(data.getContext().getParameterValue("label"), is((Object) "2026-12-18"));
	}

	@Test
	public void evaluate_shouldFillInExpressionsWithinATextDefaultAndKeepPlainText() throws Exception {
		ReportDefinition rd = new ReportDefinition();
		rd.addParameter(new Parameter("title", "Title", String.class, null, "Run on ${start_of_today|yyyy-MM-dd}"));
		rd.addParameter(new Parameter("heading", "Heading", String.class, null, "From ${start_of_today|yyyy-MM-dd} to ${endDate|yyyy-MM-dd}"));
		rd.addParameter(new Parameter("frequency", "Frequency", String.class, null, "monthly"));
		rd.addParameter(new Parameter("endDate", "End", Date.class, null, "${start_of_today-1d}"));

		ReportData data = reportDefinitionService.evaluate(rd, new EvaluationContext(ymd("2026-12-18")));

		assertThat(data.getContext().getParameterValue("title"), is((Object) "Run on 2026-12-18"));
		assertThat(data.getContext().getParameterValue("frequency"), is((Object) "monthly"));
		assertThat(data.getContext().getParameterValue("heading"), is((Object) "From 2026-12-18 to 2026-12-17"));
	}

	@Test
	public void evaluate_shouldGiveNullForADefaultThatNamesNoKnownValue() throws Exception {
		ReportDefinition rd = reportWithDefaults("${no_such_value}", "${start_of_today}");

		ReportData data = reportDefinitionService.evaluate(rd, new EvaluationContext(ymd("2026-12-18")));

		assertThat(data.getContext().getParameterValue("startDate"), nullValue());
		assertThat(dataSetValue(data, "startDate"), nullValue());
		assertThat(dataSetValue(data, "endDate"), is((Object) ymd("2026-12-18")));
	}

	@Test
	public void evaluate_shouldFailWhenDefaultsReferToEachOther() throws Exception {
		ReportDefinition rd = reportWithDefaults("${endDate-1d}", "${startDate+1d}");

		try {
			reportDefinitionService.evaluate(rd, new EvaluationContext(ymd("2026-12-18")));
			fail("Defaults that refer to each other should fail the evaluation");
		}
		catch (EvaluationException e) {
			assertThat(e.getCause(), instanceOf(ParameterException.class));
		}
	}
}