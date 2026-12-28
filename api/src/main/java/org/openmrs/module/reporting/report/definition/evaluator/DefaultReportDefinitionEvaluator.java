/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.reporting.report.definition.evaluator;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.openmrs.Cohort;
import org.openmrs.annotation.Handler;
import org.openmrs.module.reporting.cohort.definition.util.CohortFilter;
import org.openmrs.module.reporting.common.ObjectUtil;
import org.openmrs.module.reporting.dataset.DataSet;
import org.openmrs.module.reporting.dataset.definition.DataSetDefinition;
import org.openmrs.module.reporting.dataset.definition.service.DataSetDefinitionService;
import org.openmrs.module.reporting.evaluation.EvaluationContext;
import org.openmrs.module.reporting.evaluation.EvaluationException;
import org.openmrs.module.reporting.evaluation.EvaluationUtil;
import org.openmrs.module.reporting.evaluation.parameter.Mapped;
import org.openmrs.module.reporting.evaluation.parameter.Parameter;
import org.openmrs.module.reporting.evaluation.parameter.ParameterException;
import org.openmrs.module.reporting.report.ReportData;
import org.openmrs.module.reporting.report.definition.ReportDefinition;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The default implementation of a {@link ReportDefinitionEvaluator} that
 * returns ReportData that contains a single DataSet for each DataSetDefinition
 * that is configured within it
 */
@Handler(supports={ReportDefinition.class})
public class DefaultReportDefinitionEvaluator implements ReportDefinitionEvaluator {

	private static final Pattern EXPRESSION = Pattern.compile("\\$\\{([^}]*)\\}");

	protected Log log = LogFactory.getLog(this.getClass());

	@Autowired
	DataSetDefinitionService dataSetDefinitionService;

	/**
	 * Default Constructor
	 */
	public DefaultReportDefinitionEvaluator() { }

	/**
	 * Evaluates each DataSetDefinition defined in the ReportDefinition and returns these within ReportData
	 * @see ReportDefinitionEvaluator#evaluate(ReportDefinition, EvaluationContext)
	 */
	@Override
	public ReportData evaluate(ReportDefinition reportDefinition, EvaluationContext context) throws EvaluationException {

		log.debug("Evaluating report: " + reportDefinition + "(" + context.getParameterValues() + ")");

		context = ObjectUtil.nvl(context, new EvaluationContext()).shallowCopy();
		applyParameterDefaults(reportDefinition, context);
		ReportData data = new ReportData(reportDefinition, context);

		// We do this first so that we do not clear the cache between data sets if not necessary
		EvaluationContext dataSetContext = context.shallowCopy();
		try {
			if (reportDefinition.getBaseCohortDefinition() != null) {
				Cohort newCohort = CohortFilter.filter(dataSetContext, reportDefinition.getBaseCohortDefinition());
				dataSetContext.setBaseCohort(newCohort);
			}
		}
		catch (Exception ex) {
			throw new EvaluationException("baseCohort", ex);
		}

		Map<String, Mapped<? extends DataSetDefinition>> dataSetDefinitions = reportDefinition.getDataSetDefinitions();
		if (dataSetDefinitions != null) {
			for (String key : dataSetDefinitions.keySet()) {
				Mapped<? extends DataSetDefinition> mappedDataSetDefinition = dataSetDefinitions.get(key);
				EvaluationContext childContext = EvaluationContext.cloneForChild(dataSetContext, mappedDataSetDefinition);
				try {
					DataSet ds = dataSetDefinitionService.evaluate(mappedDataSetDefinition.getParameterizable(), childContext);
					data.getDataSets().put(key, ds);
				}
				catch (Exception ex) {
					throw new EvaluationException("data set '" + key + "'", ex);
				}
			}
		}
		
		return data;
	}

	/**
	 * Gives each report parameter with no value, or a null one, its default. A text default is evaluated against
	 * the context as a parameter mapping is, so ${start_of_today} or ${endDate-364d} becomes a date, after the
	 * defaults of the parameters its expressions name.
	 */
	private void applyParameterDefaults(ReportDefinition reportDefinition, EvaluationContext context) {
		Map<String, Object> pending = new LinkedHashMap<String, Object>();
		for (Parameter parameter : reportDefinition.getParameters()) {
			if (parameter.getDefaultValue() != null && context.getParameterValue(parameter.getName()) == null) {
				pending.put(parameter.getName(), parameter.getDefaultValue());
			}
		}
		boolean progress = true;
		while (progress && !pending.isEmpty()) {
			progress = false;
			for (Iterator<Map.Entry<String, Object>> i = pending.entrySet().iterator(); i.hasNext();) {
				Map.Entry<String, Object> entry = i.next();
				Object value = entry.getValue();
				if (value instanceof String) {
					String text = (String) value;
					if (refersToAny(text, pending.keySet())) {
						continue;
					}
					value = EvaluationUtil.evaluateExpression(text, context);
					if (EvaluationUtil.isExpression(text) && EvaluationUtil.stripExpression(text).equals(value)) {
						value = null;
					}
				}
				context.addParameterValue(entry.getKey(), value);
				i.remove();
				progress = true;
			}
		}
		if (!pending.isEmpty()) {
			throw new ParameterException("The defaults of report parameters " + pending.keySet() + " refer to themselves or to each other");
		}
	}

	/**
	 * @return true if any ${...} expression in the text names one of the given parameters
	 */
	private static boolean refersToAny(String text, Set<String> parameterNames) {
		Matcher matcher = EXPRESSION.matcher(text);
		while (matcher.find()) {
			String unformatted = matcher.group(1).split(EvaluationUtil.FORMAT_SEPARATOR, 2)[0];
			if (parameterNames.contains(EvaluationUtil.parseParameterNameFromExpression(unformatted))) {
				return true;
			}
		}
		return false;
	}
}
