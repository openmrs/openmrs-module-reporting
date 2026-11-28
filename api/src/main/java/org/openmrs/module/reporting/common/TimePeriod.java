/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.reporting.common;

import java.time.Period;

/**
 * Periods of time during which one might run a report.
 */
public enum TimePeriod {
    DAILY (DateUtil.DAILY, Period.ofDays(1)),
    WEEKLY (DateUtil.WEEKLY, Period.ofWeeks(1)),
    MONTHLY (DateUtil.MONTHLY, Period.ofMonths(1)),
    QUARTERLY (DateUtil.QUARTERLY, Period.ofMonths(3)),
    SEMI_ANNUALLY (null, Period.ofMonths(6)),
    YEARLY (DateUtil.ANNUALLY, Period.ofYears(1));

    private Integer dateUtilConstant;
    private Period period;

    TimePeriod(Integer dateUtilConstant, Period period) {
        this.dateUtilConstant = dateUtilConstant;
        this.period = period;
    }

    public Integer getDateUtilConstant() {
        return dateUtilConstant;
    }

    /**
     * @return the length of one period
     */
    public Period getPeriod() {
        return period;
    }

}
