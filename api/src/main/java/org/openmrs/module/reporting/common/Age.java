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

import org.openmrs.util.OpenmrsUtil;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoField;
import java.util.Date;

/**
 * Represents an Age as of a certain date
 */
public class Age {

	/**
	 * Units that the age can be returned in
	 */
	public enum Unit {
		YEARS, MONTHS
	}

	//***********************
	// PROPERTIES
	//***********************

	private Date birthDate;
	private Date currentDate;

	//***********************
	// CONSTRUCTORS
	//***********************

	/**
	 * Full Constructor
	 */
	public Age(Date birthDate) {
		this(birthDate, new Date());
	}

	/**
	 * Full Constructor
	 */
	public Age(Date birthDate, Date currentDate) {
		setBirthDate(birthDate);
		setCurrentDate(currentDate);
	}

	//***********************
	// INSTANCE METHODS
	//***********************

	/**
	 * Return the age in full years
	 */
	public Integer getFullYears() {
		if (birthDate != null) {
			return yearsBetween(startOfDay(birthDate), startOfDay(currentDate));
		}
		return null;
	}

	/**
	 * Return the age in full months
	 */
	public Integer getFullMonths() {
		if (birthDate != null) {
			return monthsBetween(startOfDay(birthDate), startOfDay(currentDate));
		}
		return null;
	}

	/**
	 * Return the age in full months since last birthday
	 */
	public Integer getFullMonthsSinceLastBirthday() {
		if (birthDate != null) {
			int fullMonths = getFullMonths();
			return fullMonths % 12;
		}
		return null;
	}

	@Override
	public boolean equals(Object o) {
		if (o == null || !(o instanceof Age)) {
			return false;
		}
		Age other = (Age) o;
		return OpenmrsUtil.nullSafeEquals(getBirthDate(), other.getBirthDate()) && OpenmrsUtil.nullSafeEquals(getCurrentDate(), other.getCurrentDate());
	}

	@Override
	public int hashCode() {
		return (getBirthDate() != null ? getBirthDate().hashCode() : 0) + (getCurrentDate() != null ? getCurrentDate().hashCode() : 0);
	}

	/**
	 * @see Object#toString()
	 */
	public String toString() {
		return ObjectUtil.nvlStr(getFullYears(), "");
	}

	//***********************
	// PROPERTY ACCESS
	//***********************

	/**
	 * @return the birthDate
	 */
	public Date getBirthDate() {
		return new Date(birthDate.getTime());
	}

	/**
	 * @param birthDate the birthDate to set
	 */
	public void setBirthDate(Date birthDate) {
		this.birthDate = birthDate != null ? new Date(birthDate.getTime()) : new Date();
	}

	/**
	 * @return the currentDate
	 */
	public Date getCurrentDate() {
		return new Date(currentDate.getTime());
	}

	/**
	 * @param currentDate the currentDate to set
	 */
	public void setCurrentDate(Date currentDate) {
		this.currentDate = currentDate != null ? new Date(currentDate.getTime()) : new Date();
	}

	//***********************
	// DATE ARITHMETIC
	//***********************

	/**
	 * @return the first moment of the date's day in the JVM's time zone, as a date and time there
	 */
	private static LocalDateTime startOfDay(Date date) {
		ZoneId zone = ZoneId.systemDefault();
		return DateUtil.toZonedDateTime(date).toLocalDate().atStartOfDay(zone).toLocalDateTime();
	}

	/**
	 * Counts whole years as Joda-Time did. A year that starts on or after February 29 of a leap year
	 * ends a day earlier in a common year, so February 29, 2020 to February 28, 2021 is one year.
	 */
	static int yearsBetween(LocalDateTime start, LocalDateTime end) {
		if (end.isBefore(start)) {
			return -yearsBetween(end, start);
		}
		long startRem = millisIntoYear(start);
		long endRem = millisIntoYear(end);
		if (startRem >= FEBRUARY_29) {
			if (start.toLocalDate().isLeapYear()) {
				if (!end.toLocalDate().isLeapYear()) {
					startRem -= MILLIS_PER_DAY;
				}
			} else if (endRem >= FEBRUARY_29 && end.toLocalDate().isLeapYear()) {
				endRem -= MILLIS_PER_DAY;
			}
		}
		int years = end.getYear() - start.getYear();
		return endRem < startRem ? years - 1 : years;
	}

	/**
	 * Counts whole months as Joda-Time did. A month that ends on the last day of a month is whole even
	 * when it started on a later day of the month, so January 31 to February 28 is one month.
	 */
	static int monthsBetween(LocalDateTime start, LocalDateTime end) {
		if (end.isBefore(start)) {
			return -monthsBetween(end, start);
		}
		long months = (end.getYear() - start.getYear()) * 12L + end.getMonthValue() - start.getMonthValue();
		if (end.getDayOfMonth() == end.toLocalDate().lengthOfMonth() && start.getDayOfMonth() > end.getDayOfMonth()) {
			start = start.withDayOfMonth(end.getDayOfMonth());
		}
		if (end.getDayOfMonth() < start.getDayOfMonth()
		        || end.getDayOfMonth() == start.getDayOfMonth() && end.toLocalTime().isBefore(start.toLocalTime())) {
			months--;
		}
		return Math.toIntExact(months);
	}

	private static final long MILLIS_PER_DAY = 86_400_000L;

	/** how far into its year February 29 starts */
	private static final long FEBRUARY_29 = 59 * MILLIS_PER_DAY;

	private static long millisIntoYear(LocalDateTime dateTime) {
		return (dateTime.getDayOfYear() - 1) * MILLIS_PER_DAY + dateTime.getLong(ChronoField.MILLI_OF_DAY);
	}
}
