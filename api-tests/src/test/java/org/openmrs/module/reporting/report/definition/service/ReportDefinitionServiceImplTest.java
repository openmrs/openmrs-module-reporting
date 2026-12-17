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


import org.apache.commons.lang.time.DateUtils;
import org.junit.Test;
import org.openmrs.api.context.Context;
import org.openmrs.module.reporting.cohort.definition.AgeCohortDefinition;
import org.openmrs.module.reporting.cohort.definition.CompositionCohortDefinition;
import org.openmrs.module.reporting.cohort.definition.service.CohortDefinitionService;
import org.openmrs.module.reporting.common.DateUtil;
import org.openmrs.module.reporting.dataset.DataSet;
import org.openmrs.module.reporting.dataset.definition.SqlDataSetDefinition;
import org.openmrs.module.reporting.dataset.definition.service.DataSetDefinitionService;
import org.openmrs.module.reporting.evaluation.EvaluationContext;
import org.openmrs.module.reporting.evaluation.parameter.Mapped;
import org.openmrs.module.reporting.evaluation.parameter.Parameter;
import org.openmrs.module.reporting.evaluation.parameter.ParameterException;
import org.openmrs.module.reporting.evaluation.parameter.ParameterizableUtil;
import org.openmrs.module.reporting.report.ReportData;
import org.openmrs.module.reporting.report.ReportRequest;
import org.openmrs.module.reporting.report.ReportRequest.Priority;
import org.openmrs.module.reporting.report.ReportRequest.Status;
import org.openmrs.module.reporting.report.definition.ReportDefinition;
import org.openmrs.module.reporting.report.renderer.CsvReportRenderer;
import org.openmrs.module.reporting.report.renderer.RenderingMode;
import org.openmrs.module.reporting.report.service.ReportService;
import org.openmrs.test.BaseModuleContextSensitiveTest;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.sameInstance;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThat;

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

	@Test
	public void evaluate_shouldGiveAParameterWithNoValueItsExpressionDefault() throws Exception {
		ReportDefinition rd = personsCreatedBeforeEndDate("${start_of_today}");

		Number withoutEndDate = countPersons(reportDefinitionService.evaluate(rd, new EvaluationContext()));

		EvaluationContext today = new EvaluationContext();
		today.addParameterValue("endDate", DateUtil.getStartOfDay(new Date()));
		assertThat(withoutEndDate.intValue(), greaterThan(0));
		assertThat(withoutEndDate.intValue(), is(countPersons(reportDefinitionService.evaluate(rd, today)).intValue()));
	}

	@Test
	public void evaluate_shouldGiveAParameterWithNoValueItsDefaultWhenTheReportIsMapped() throws Exception {
		ReportDefinition rd = personsCreatedBeforeEndDate("${start_of_today}");
		Mapped<ReportDefinition> mapped = new Mapped<ReportDefinition>(rd, new HashMap<String, Object>());

		Number withoutEndDate = countPersons(reportDefinitionService.evaluate(mapped, new EvaluationContext()));

		assertThat(withoutEndDate.intValue(), greaterThan(0));
	}

	@Test
	public void evaluate_shouldPreferTheCallersValueToTheDefault() throws Exception {
		ReportDefinition rd = personsCreatedBeforeEndDate("${start_of_today}");
		EvaluationContext context = new EvaluationContext();
		context.addParameterValue("endDate", DateUtil.getDateTime(2000, 1, 1));

		assertThat(countPersons(reportDefinitionService.evaluate(rd, context)).intValue(), is(0));
	}

	@Test
	public void evaluate_shouldResolveADefaultThatRefersToADefaultDeclaredAfterIt() throws Exception {
		ReportDefinition rd = personsCreatedBeforeEndDate("${start_of_today}");
		rd.getParameters().add(0, new Parameter("startDate", "Start date", Date.class, null, "${endDate-364d}"));
		EvaluationContext context = reportDefinitionService.evaluate(rd, new EvaluationContext()).getContext();

		Date today = DateUtil.getStartOfDay(context.getEvaluationDate());
		assertThat(context.getParameterValue("startDate"), is((Object) DateUtils.addDays(today, -364)));
	}

	@Test
	public void evaluate_shouldLeaveAParameterWhoseDefaultCannotResolveWithoutAValue() throws Exception {
		ReportDefinition rd = personsCreatedBeforeEndDate(null);
		rd.addParameter(new Parameter("startDate", "Start date", Date.class, null, "${endDate-364d}"));
		EvaluationContext context = reportDefinitionService.evaluate(rd, new EvaluationContext()).getContext();

		assertThat(context.getParameterValue("startDate"), nullValue());
	}

	@Test
	public void evaluate_shouldKeepANullValueTheCallerGave() throws Exception {
		ReportDefinition rd = personsCreatedBeforeEndDate("${start_of_today}");
		EvaluationContext context = new EvaluationContext();
		context.addParameterValue("endDate", null);

		ReportData data = reportDefinitionService.evaluate(rd, context);

		assertThat(data.getContext().getParameterValue("endDate"), nullValue());
	}

	@Test
	public void evaluate_shouldKeepTheNullValueASavedRequestGaveAParameterWithADefault() throws Exception {
		ReportDefinition rd = personsCreatedBeforeEndDate(null);
		rd.setName("Persons created before the end date");
		rd.getParameter("endDate").setDefaultValue(DateUtil.getDateTime(2000, 1, 1));
		reportDefinitionService.saveDefinition(rd);
		Map<String, Object> mappings = new HashMap<String, Object>();
		mappings.put("endDate", null);
		RenderingMode mode = new RenderingMode(new CsvReportRenderer(), "CSV", null, 100);
		ReportRequest request = new ReportRequest(new Mapped<ReportDefinition>(rd, mappings), null, mode, Priority.NORMAL, null);
		request.setStatus(Status.COMPLETED);
		reportService.saveReportRequest(request);
		Context.flushSession();
		Context.clearSession();

		Mapped<ReportDefinition> saved = reportService.getReportRequestByUuid(request.getUuid()).getReportDefinition();
		ReportData data = reportDefinitionService.evaluate(saved, new EvaluationContext());

		assertThat(saved.getParameterMappings().containsKey("endDate"), is(true));
		assertThat(data.getContext().getParameterValue("endDate"), nullValue());
	}

	@Test
	public void evaluate_shouldGiveADataSetParameterWithNoValueItsDefault() throws Exception {
		SqlDataSetDefinition dsd = new SqlDataSetDefinition();
		dsd.setSqlQuery("select count(*) as n from person where date_created < :endDate");
		dsd.addParameter(new Parameter("endDate", "End date", Date.class, null, "${start_of_today}"));
		EvaluationContext context = new EvaluationContext();

		DataSet data = Context.getService(DataSetDefinitionService.class).evaluate(dsd, context);

		assertThat(data.getContext().getParameterValue("endDate"), is((Object) DateUtil.getStartOfDay(context.getEvaluationDate())));
		assertThat(context.containsParameter("endDate"), is(false));
	}

	@Test
	public void evaluate_shouldResolveADefaultThatRefersToAValueEqualToItsOwnName() throws Exception {
		ReportDefinition rd = personsCreatedBeforeEndDate("${start_of_today}");
		rd.addParameter(new Parameter("status", "Status", String.class));
		rd.addParameter(new Parameter("label", "Label", String.class, null, "${status}"));
		EvaluationContext context = new EvaluationContext();
		context.addParameterValue("status", "status");

		ReportData data = reportDefinitionService.evaluate(rd, context);

		assertThat(data.getContext().getParameterValue("label"), is((Object) "status"));
	}

	@Test
	public void evaluate_shouldWaitForEachPartOfADefault() throws Exception {
		ReportDefinition rd = personsCreatedBeforeEndDate("${start_of_today}");
		rd.addParameter(new Parameter("first", "First", String.class, null, "A"));
		rd.addParameter(new Parameter("label", "Label", String.class, null, "${first}-${second}"));
		rd.addParameter(new Parameter("second", "Second", String.class, null, "B"));
		EvaluationContext context = reportDefinitionService.evaluate(rd, new EvaluationContext()).getContext();

		assertThat(context.getParameterValue("label"), is((Object) "A-B"));
	}

	@Test(expected = ParameterException.class)
	public void evaluate_shouldFailForADefaultThatNamesNoKnownValue() throws Exception {
		reportDefinitionService.evaluate(personsCreatedBeforeEndDate("${start_of_tody}"), new EvaluationContext());
	}

	@Test
	public void evaluate_shouldAddTheDefaultValuesToTheContextOfTheReportDataAndNotToTheCallersContext() throws Exception {
		ReportDefinition rd = personsCreatedBeforeEndDate("${start_of_today}");
		EvaluationContext context = new EvaluationContext();

		ReportData data = reportDefinitionService.evaluate(rd, context);

		assertThat(data.getContext().getParameterValue("endDate"), is((Object) DateUtil.getStartOfDay(context.getEvaluationDate())));
		assertThat(context.containsParameter("endDate"), is(false));
	}

	@Test
	public void evaluate_shouldEvaluateWithTheCallersContextWhenNoDefaultIsApplied() throws Exception {
		ReportDefinition rd = personsCreatedBeforeEndDate("${start_of_today}");
		EvaluationContext context = new EvaluationContext();
		context.addParameterValue("endDate", DateUtil.getDateTime(2000, 1, 1));

		assertThat(reportDefinitionService.evaluate(rd, context).getContext(), sameInstance(context));
	}

	@Test
	public void evaluate_shouldNotGiveADefaultToTheNextDefinitionEvaluatedWithTheSameContext() throws Exception {
		ReportDefinition withDefault = personsCreatedBeforeEndDate("${start_of_today}");
		ReportDefinition withoutDefault = personsCreatedBeforeEndDate(null);
		EvaluationContext context = new EvaluationContext();

		assertThat(countPersons(reportDefinitionService.evaluate(withDefault, context)).intValue(), greaterThan(0));

		assertThat(countPersons(reportDefinitionService.evaluate(withoutDefault, context)).intValue(), is(0));
	}

	@Test
	public void evaluate_shouldClearTheCacheOfNestedEvaluationsWhenADefaultIsApplied() throws Exception {
		AgeCohortDefinition age = new AgeCohortDefinition();
		age.addParameter(new Parameter("minAge", "Minimum age", Integer.class));
		CompositionCohortDefinition composition = new CompositionCohortDefinition();
		composition.addParameter(new Parameter("minAge", "Minimum age", Integer.class, null, 0));
		composition.addSearch("age", age, ParameterizableUtil.createParameterMappings("minAge=${minAge}"));
		composition.setCompositionString("age");
		EvaluationContext given = new EvaluationContext();
		given.addParameterValue("minAge", 0);
		EvaluationContext defaulted = new EvaluationContext();

		Context.getService(CohortDefinitionService.class).evaluate(composition, given);
		Context.getService(CohortDefinitionService.class).evaluate(composition, defaulted);

		assertThat(defaulted.getCache().keySet(), is(given.getCache().keySet()));
	}

	@Test
	public void evaluate_shouldGiveANullDefaultWhenItRefersToAValueTheContextHoldsAsNull() throws Exception {
		ReportDefinition rd = personsCreatedBeforeEndDate("${start_of_today}");
		rd.addParameter(new Parameter("label", "Label", String.class, null, "${status}"));
		EvaluationContext context = new EvaluationContext();
		context.addParameterValue("status", null);

		ReportData data = reportDefinitionService.evaluate(rd, context);

		assertThat(data.getContext().containsParameter("label"), is(true));
		assertThat(data.getContext().getParameterValue("label"), nullValue());
	}

	@Test
	public void evaluate_shouldGiveANullDefaultWhenItRefersToAContextValueHeldAsNull() throws Exception {
		ReportDefinition rd = personsCreatedBeforeEndDate("${start_of_today}");
		rd.addParameter(new Parameter("label", "Label", String.class, null, "${generatedBy}"));
		EvaluationContext context = new EvaluationContext();
		context.addContextValue("generatedBy", null);

		ReportData data = reportDefinitionService.evaluate(rd, context);

		assertThat(data.getContext().containsParameter("label"), is(true));
		assertThat(data.getContext().getParameterValue("label"), nullValue());
	}

	@Test
	public void evaluate_shouldGiveANullValueToDefaultsThatReferToEachOther() throws Exception {
		ReportDefinition rd = personsCreatedBeforeEndDate("${start_of_today}");
		rd.addParameter(new Parameter("first", "First", String.class, null, "${second}"));
		rd.addParameter(new Parameter("second", "Second", String.class, null, "${first}"));
		rd.addParameter(new Parameter("self", "Self", String.class, null, "${self}"));

		EvaluationContext context = reportDefinitionService.evaluate(rd, new EvaluationContext()).getContext();

		for (String name : new String[] { "first", "second", "self" }) {
			assertThat(context.containsParameter(name), is(true));
			assertThat(context.getParameterValue(name), nullValue());
		}
	}

	private ReportDefinition personsCreatedBeforeEndDate(String endDateDefault) {
		SqlDataSetDefinition dsd = new SqlDataSetDefinition();
		dsd.setSqlQuery("select count(*) as n from person where date_created < :endDate");
		dsd.addParameter(new Parameter("endDate", "End date", Date.class));

		ReportDefinition rd = new ReportDefinition();
		rd.addParameter(new Parameter("endDate", "End date", Date.class, null, endDateDefault));
		rd.addDataSetDefinition("persons", dsd, ParameterizableUtil.createParameterMappings("endDate=${endDate}"));
		return rd;
	}

	private Number countPersons(ReportData data) {
		return (Number) data.getDataSets().get("persons").iterator().next().getColumnValue("n");
	}
}
