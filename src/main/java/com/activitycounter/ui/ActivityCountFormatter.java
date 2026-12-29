/*
 * Copyright (c) 2026, maximuis94 <https://github.com/maximuis94>
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */

package com.activitycounter.ui;

import com.activitycounter.ActivityCounterPlugin;
import java.util.Locale;

/**
 * Shared count formatting for the sidebar and in-game overlay.
 */
final class ActivityCountFormatter
{
	private ActivityCountFormatter()
	{
	}

	static String formatActivityCount(int count, int secondsPassed, boolean isHourly, int target,
		boolean showPercentage, boolean useCompactNotation)
	{
		if (target > 0)
		{
			return formatTargetProgress(count, target, showPercentage, useCompactNotation);
		}
		return ActivityCounterPlugin.formatCountDisplay(count, secondsPassed, isHourly);
	}

	static String formatTargetProgress(int count, int target, boolean showPercentage, boolean useCompactNotation)
	{
		if (target <= 0)
		{
			return String.format("%,d", count);
		}
		if (showPercentage)
		{
			double percentage = count * 100.0 / target;
			return String.format("%,.1f%%", percentage);
		}
		if (useCompactNotation && (Math.abs((long) count) >= 100_000 || target >= 100_000))
		{
			return formatCompactNumber(count) + "/" + formatCompactNumber(target);
		}
		return String.format("%,d / %,d", count, target);
	}

	private static String formatCompactNumber(int value)
	{
		long absoluteValue = Math.abs((long) value);
		if (absoluteValue < 1_000)
		{
			return Integer.toString(value);
		}

		double divisor;
		String suffix;
		if (absoluteValue >= 1_000_000_000)
		{
			divisor = 1_000_000_000.0;
			suffix = "B";
		}
		else if (absoluteValue >= 1_000_000)
		{
			divisor = 1_000_000.0;
			suffix = "M";
		}
		else
		{
			divisor = 1_000.0;
			suffix = "k";
		}

		String formatted = String.format(Locale.ROOT, "%.1f", value / divisor);
		if (formatted.endsWith(".0"))
		{
			formatted = formatted.substring(0, formatted.length() - 2);
		}
		return formatted + suffix;
	}
}
