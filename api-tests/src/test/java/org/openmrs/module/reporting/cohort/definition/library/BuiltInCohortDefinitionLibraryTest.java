/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.reporting.cohort.definition.library;

import org.junit.Before;
import org.junit.Test;
import org.openmrs.CareSetting;
import org.openmrs.Concept;
import org.openmrs.Drug;
import org.openmrs.EncounterType;
import org.openmrs.module.reporting.cohort.definition.AgeCohortDefinition;
import org.openmrs.module.reporting.cohort.definition.BirthAndDeathCohortDefinition;
import org.openmrs.module.reporting.cohort.definition.CohortDefinition;
import org.openmrs.module.reporting.cohort.definition.ConditionCohortDefinition;
import org.openmrs.module.reporting.cohort.definition.DrugOrderCohortDefinition;
import org.openmrs.module.reporting.cohort.definition.EncounterCohortDefinition;
import org.openmrs.module.reporting.cohort.definition.GenderCohortDefinition;
import org.openmrs.module.reporting.cohort.definition.MappedParametersCohortDefinition;
import org.openmrs.module.reporting.common.DurationUnit;
import org.openmrs.module.reporting.definition.library.DocumentedDefinition;
import org.openmrs.module.reporting.evaluation.parameter.Parameter;
import org.openmrs.module.reporting.evaluation.parameter.Mapped;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Properties;

import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertThat;
import static org.junit.Assert.assertTrue;
import static org.openmrs.module.reporting.common.ReportingMatchers.hasParameter;

/**
 *
 */
public class BuiltInCohortDefinitionLibraryTest {

    private BuiltInCohortDefinitionLibrary library;

    @Before
    public void setUp() throws Exception {
        library = new BuiltInCohortDefinitionLibrary();
    }

    @Test
    public void testGetMales() throws Exception {
        GenderCohortDefinition males = library.getMales();
        assertTrue(GenderCohortDefinition.class.isAssignableFrom(males.getClass()));
        assertThat(males.getParameters().size(), is(0));
        assertThat(males.getMaleIncluded(), is(true));
        assertThat(males.getFemaleIncluded(), is(false));
        assertThat(males.getUnknownGenderIncluded(), is(false));
    }

    @Test
    public void testGetFemales() throws Exception {
        GenderCohortDefinition females = library.getFemales();
        assertTrue(GenderCohortDefinition.class.isAssignableFrom(females.getClass()));
        assertThat(females.getParameters().size(), is(0));
        assertThat(females.getMaleIncluded(), is(false));
        assertThat(females.getFemaleIncluded(), is(true));
        assertThat(females.getUnknownGenderIncluded(), is(false));
    }

    @Test
    public void testGetUnknownGender() throws Exception {
        GenderCohortDefinition unknownGender = library.getUnknownGender();
        assertTrue(GenderCohortDefinition.class.isAssignableFrom(unknownGender.getClass()));
        assertThat(unknownGender.getParameters().size(), is(0));
        assertThat(unknownGender.getMaleIncluded(), is(false));
        assertThat(unknownGender.getFemaleIncluded(), is(false));
        assertThat(unknownGender.getUnknownGenderIncluded(), is(true));
    }

    @Test
    public void testGetUpToAgeOnDate() throws Exception {
        AgeCohortDefinition upToAgeOnDate = library.getUpToAgeOnDate();
        assertTrue(AgeCohortDefinition.class.isAssignableFrom(upToAgeOnDate.getClass()));
        assertThat(upToAgeOnDate, hasParameter("effectiveDate", Date.class));
        assertThat(upToAgeOnDate, hasParameter("maxAge", Integer.class));
        assertThat(upToAgeOnDate, hasProperty("maxAgeUnit", is(DurationUnit.YEARS)));
    }

    @Test
    public void testGetAtLeastAgeOnDate() throws Exception {
        AgeCohortDefinition atLeastAgeOnDate = library.getAtLeastAgeOnDate();
        assertTrue(AgeCohortDefinition.class.isAssignableFrom(atLeastAgeOnDate.getClass()));
        assertThat(atLeastAgeOnDate, hasParameter("effectiveDate", Date.class));
        assertThat(atLeastAgeOnDate, hasParameter("minAge", Integer.class));
        assertThat(atLeastAgeOnDate, hasProperty("minAgeUnit", is(DurationUnit.YEARS)));
    }
    
    @Test
    public void testGetAgeInRangeOnDate() throws Exception {
        AgeCohortDefinition ageInRangeOnDate = library.getAgeInRangeOnDate();
        assertThat(ageInRangeOnDate, hasParameter("effectiveDate", Date.class));
        assertThat(ageInRangeOnDate, hasParameter("minAge", Integer.class));
        assertThat(ageInRangeOnDate, hasProperty("minAgeUnit", is(DurationUnit.YEARS)));
        assertThat(ageInRangeOnDate, hasParameter("maxAge", Integer.class));
        assertThat(ageInRangeOnDate, hasProperty("maxAgeUnit", is(DurationUnit.YEARS)));
    }
    
    @Test
    public void testGetAnyEncounterDuringPeriod() throws Exception {
        CohortDefinition cd = library.getAnyEncounterDuringPeriod();
        assertThat(cd, hasParameter("startDate", Date.class));
        assertThat(cd, hasParameter("endDate", Date.class));
        assertTrue(cd instanceof MappedParametersCohortDefinition);
        Mapped<CohortDefinition> wrapped = ((MappedParametersCohortDefinition) cd).getWrapped();
        assertTrue(wrapped.getParameterizable() instanceof EncounterCohortDefinition);
        assertThat((String) wrapped.getParameterMappings().get("onOrAfter"), is("${startDate}"));
        assertThat((String) wrapped.getParameterMappings().get("onOrBefore"), is("${endDate}"));
    }

    @Test
    public void testGetAnyEncounterOfTypesDuringPeriod() throws Exception {
        CohortDefinition cd = library.getAnyEncounterOfTypesDuringPeriod();
        assertThat(cd, hasParameter("startDate", Date.class));
        assertThat(cd, hasParameter("endDate", Date.class));
        assertThat(cd, hasParameter("encounterTypes", EncounterType.class, List.class));
        assertTrue(cd instanceof MappedParametersCohortDefinition);
        Mapped<CohortDefinition> wrapped = ((MappedParametersCohortDefinition) cd).getWrapped();
        assertTrue(wrapped.getParameterizable() instanceof EncounterCohortDefinition);
        assertThat((String) wrapped.getParameterMappings().get("onOrAfter"), is("${startDate}"));
        assertThat((String) wrapped.getParameterMappings().get("onOrBefore"), is("${endDate}"));
        assertThat((String) wrapped.getParameterMappings().get("encounterTypeList"), is("${encounterTypes}"));
    }
    
    @Test
    public void testGetBornDuringPeriod() throws Exception {
        CohortDefinition cd = library.getBornDuringPeriod();
        assertTrue(cd instanceof MappedParametersCohortDefinition);
        assertTrue(((MappedParametersCohortDefinition) cd).getWrapped().getParameterizable() instanceof BirthAndDeathCohortDefinition);
        assertThat(cd, hasParameter("startDate", Date.class));
        assertThat(cd, hasParameter("endDate", Date.class));
    }
    
    @Test
    public void testGetDiedDuringPeriod() throws Exception {
        CohortDefinition cd = library.getDiedDuringPeriod();
        assertTrue(cd instanceof MappedParametersCohortDefinition);
        assertTrue(((MappedParametersCohortDefinition) cd).getWrapped().getParameterizable() instanceof BirthAndDeathCohortDefinition);
        assertThat(cd, hasParameter("startDate", Date.class));
        assertThat(cd, hasParameter("endDate", Date.class));
    }

    @Test
    public void testGetConditonSearchAdavanced() throws Exception {
        CohortDefinition cd = library.getConditonSearchAdvanced();
        assertTrue(ConditionCohortDefinition.class.isAssignableFrom(cd.getClass()));
        assertThat(cd, hasParameter("onsetDateOnOrBefore", Date.class));
        assertThat(cd, hasParameter("onsetDateOnOrAfter", Date.class));
        assertThat(cd, hasParameter("endDateOnOrBefore", Date.class));
        assertThat(cd, hasParameter("endDateOnOrAfter", Date.class));
        assertThat(cd, hasParameter("createdOnOrBefore", Date.class));
        assertThat(cd, hasParameter("createdOnOrAfter", Date.class));
        assertThat(cd, hasParameter("activeOnDate", Date.class));
        assertThat(cd, hasParameter("conditionNonCoded", String.class));
        assertThat(cd, hasParameter("conditionCoded", Concept.class));
    }

    @Test
    public void testGetDrugOrderSearch() throws Exception {
        CohortDefinition cd = library.getDrugOrderSearch();
        assertTrue(DrugOrderCohortDefinition.class.isAssignableFrom(cd.getClass()));
        assertThat(cd.getParameters().size(), is(6));
        assertThat(cd, hasParameter("drugs", Drug.class, List.class));
        assertThat(cd, hasParameter("careSetting", CareSetting.class));
        assertThat(cd, hasParameter("activeOnOrAfter", Date.class));
        assertThat(cd, hasParameter("activeOnOrBefore", Date.class));
        assertThat(cd, hasParameter("activatedOnOrAfter", Date.class));
        assertThat(cd, hasParameter("activatedOnOrBefore", Date.class));
    }

    @Test
    public void testEveryDefinitionAndParameterHasAMessage() throws Exception {
        Properties messages = new Properties();
        InputStream in = getClass().getClassLoader().getResourceAsStream("messages.properties");
        try {
            messages.load(in);
        }
        finally {
            in.close();
        }
        List<String> missing = new ArrayList<String>();
        for (Method method : BuiltInCohortDefinitionLibrary.class.getMethods()) {
            DocumentedDefinition documented = method.getAnnotation(DocumentedDefinition.class);
            if (documented == null) {
                continue;
            }
            String key = BuiltInCohortDefinitionLibrary.PREFIX + documented.value();
            for (String code : new String[] { key + ".name", key + ".description" }) {
                if (!messages.containsKey(code)) {
                    missing.add(code);
                }
            }
            CohortDefinition cd = (CohortDefinition) method.invoke(library);
            for (Parameter parameter : cd.getParameters()) {
                if (!messages.containsKey(parameter.getLabel())) {
                    missing.add(documented.value() + ": " + parameter.getLabel());
                }
            }
        }
        assertTrue("Missing messages: " + missing, missing.isEmpty());
    }
}
