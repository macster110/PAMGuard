package dataMap.layoutFX;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;

import PamController.OfflineDataStore;
import PamController.PamController;
import dataMap.DataMapControl;
import dataMap.OfflineDataMap;
import dataMap.OfflineDataMapPoint;
import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;
import pamViewFX.fxNodes.pamScrollers.acousticScroller.ScrollBarPane;

/**
 * A scroll bar which shows a summary of the data. This allows users to scroll to different sections of the data, 
 * 
 */
public class DataMapScrollBar extends ScrollBarPane {

	private DataMapControl dataMapControl;

	public DataMapScrollBar(DataMapControl dataMapControl) {
		super();
		this.dataMapControl=dataMapControl;
		
		this.widthProperty().addListener((obsVal, oldval, newVal)->{
			paintDataSummary();
		});
		
		this.heightProperty().addListener((obsVal, oldval, newVal)->{
			paintDataSummary();
		});
		
		//the data summary is drawn against the scroll bar range, so redraw it if the range changes.
		this.getMaxValueProperty().addListener((obsVal, oldval, newVal)->{
			paintDataSummary();
		});
		
		this.getScrollBox().setRangeButtonVisible(true);
	}

	/**
	 * Paint a summary of the data
	 */
	public void paintDataSummary() {
		
		this.getDrawCanvas().getGraphicsContext2D().clearRect(0, 0, this.getWidth(), this.getHeight());

		ArrayList<OfflineDataStore> offlineDataStores = PamController.getInstance().findOfflineDataStores();
		OfflineDataStore aSource;
		
		Color color = Color.DODGERBLUE;
		
		this.getDrawCanvas().getGraphicsContext2D().setStroke(color);
		this.getDrawCanvas().getGraphicsContext2D().setGlobalAlpha(0.3);

		for (int i = 0; i < offlineDataStores.size(); i++) {
			aSource = offlineDataStores.get(i);				
			paintOfflineDataSource(aSource);
		}
		
		paintDateTicks();
	}
	
	/**
	 * Tick steps for the date ticks, smallest first. Steps of a month or more are
	 * calendar months and years rather than fixed numbers of milliseconds.
	 */
	private static final long[] TICK_STEPS_MILLIS = {60000L, 5*60000L, 15*60000L, 30*60000L, 
			3600000L, 3*3600000L, 6*3600000L, 12*3600000L, 86400000L, 2*86400000L, 7*86400000L};
	
	/**
	 * Tick steps in months, used once TICK_STEPS_MILLIS are all too small.
	 */
	private static final int[] TICK_STEPS_MONTHS = {1, 3, 6, 12, 24, 60, 120};
	
	/**
	 * Minimum spacing in pixels between date ticks, so that the labels don't overlap.
	 */
	private static final double MIN_TICK_SPACING = 90;
	
	/**
	 * Colour of the date ticks and labels. Mid grey so it reads in light and dark schemes.
	 */
	private static final Color TICK_COLOUR = Color.gray(0.5);
	
	/**
	 * Paint date ticks along the top of the scroll bar. The step and the label format
	 * depend on how much time the scroll bar covers: times of day for a short data set,
	 * then days, months and years as the data set gets longer.
	 */
	private void paintDateTicks() {
		GraphicsContext g = this.getDrawCanvas().getGraphicsContext2D();
		double width = this.getDrawCanvas().getWidth();
		double rangeMillis = this.getMaxVal() - this.getMinVal();
		long firstTime = dataMapControl.getFirstTime();
		if (width<=0 || rangeMillis<=0 || firstTime==Long.MAX_VALUE) return;
		long lastTime = firstTime + (long) rangeMillis;
		
		//the smallest step which leaves enough room for the labels. 
		double minStepMillis = MIN_TICK_SPACING*rangeMillis/width;
		
		ZoneOffset utc = ZoneOffset.UTC;
		ArrayList<Long> ticks = new ArrayList<Long>();
		DateTimeFormatter format;
		long stepMillis = -1;
		for (int i=0; i<TICK_STEPS_MILLIS.length; i++) {
			if (TICK_STEPS_MILLIS[i]>=minStepMillis) {
				stepMillis = TICK_STEPS_MILLIS[i];
				break;
			}
		}
		if (stepMillis>0) {
			//fixed steps, which in UTC always line up with whole minutes, hours and days.
			long t = (firstTime/stepMillis)*stepMillis;
			if (stepMillis == 7*86400000L) {
				//weeks start on a Monday rather than on whatever day the epoch was.
				LocalDate d = Instant.ofEpochMilli(firstTime).atZone(utc).toLocalDate();
				d = d.minusDays(d.getDayOfWeek().getValue()-1);
				t = d.atStartOfDay(utc).toInstant().toEpochMilli();
			}
			for (; t<=lastTime; t+=stepMillis) {
				if (t>=firstTime) ticks.add(t);
			}
			if (stepMillis < 86400000L) {
				format = DateTimeFormatter.ofPattern("HH:mm");
			}
			else {
				format = DateTimeFormatter.ofPattern("d MMM");
			}
		}
		else {
			int stepMonths = TICK_STEPS_MONTHS[TICK_STEPS_MONTHS.length-1];
			for (int i=0; i<TICK_STEPS_MONTHS.length; i++) {
				if (TICK_STEPS_MONTHS[i]*30.44*86400000. >= minStepMillis) {
					stepMonths = TICK_STEPS_MONTHS[i];
					break;
				}
			}
			ZonedDateTime start = Instant.ofEpochMilli(firstTime).atZone(utc);
			//start on a month (or year) that is a whole number of steps into the year.
			int monthIndex = start.getYear()*12 + start.getMonthValue()-1;
			monthIndex = (monthIndex/stepMonths)*stepMonths;
			ZonedDateTime t = ZonedDateTime.of(monthIndex/12, monthIndex%12+1, 1, 0, 0, 0, 0, utc);
			while (t.toInstant().toEpochMilli()<=lastTime) {
				long millis = t.toInstant().toEpochMilli();
				if (millis>=firstTime) ticks.add(millis);
				t = t.plusMonths(stepMonths);
			}
			if (stepMonths < 12) {
				format = DateTimeFormatter.ofPattern("MMM yyyy");
			}
			else {
				format = DateTimeFormatter.ofPattern("yyyy");
			}
		}
		
		//times of day are labelled with the date at midnight so the day is still clear.
		DateTimeFormatter dayFormat = DateTimeFormatter.ofPattern("d MMM");
		boolean timeOfDay = stepMillis>0 && stepMillis<86400000L;
		
		g.save();
		g.setGlobalAlpha(1);
		g.setStroke(TICK_COLOUR);
		g.setFill(TICK_COLOUR);
		g.setLineWidth(1);
		g.setFont(Font.font(10));
		g.setTextAlign(TextAlignment.LEFT);
		g.setTextBaseline(VPos.TOP);
		for (Long tick : ticks) {
			double x = Math.round(time2Pixel(tick))+0.5;
			g.strokeLine(x, 0, x, 6);
			ZonedDateTime zdt = Instant.ofEpochMilli(tick).atZone(utc);
			String label;
			if (timeOfDay && zdt.getHour()==0 && zdt.getMinute()==0) {
				label = dayFormat.format(zdt);
			}
			else {
				label = format.format(zdt);
			}
			//don't let the last label run off the end of the scroll bar.
			if (x+3+label.length()*6 < width) {
				g.fillText(label, x+3, 1);
			}
		}
		g.restore();
	}

	/**
	 * Paint the data on the canvas. 
	 * @param dataSource - the dta source. 
	 */
	private void paintOfflineDataSource(OfflineDataStore dataSource) {
		if (dataMapControl.getMappedDataBlocks()==null) return;

		OfflineDataMap aMap;		
		for (int i = 0; i < dataMapControl.getMappedDataBlocks().size(); i++) {
			aMap = dataMapControl.getMappedDataBlocks().get(i).getOfflineDataMap(dataSource);
			if (aMap == null) {
				continue;
			}
			long lastTime;
			OfflineDataMapPoint aPoint;
			for (int j=0; j<aMap.getMapPoints().size(); j++) {
				aPoint= (OfflineDataMapPoint) aMap.getMapPoints().get(j);

				//now have to paint the canvas. To be efficient find the start pixel, then iterate through all the 
				//the other pixels. 
				double startPixel = time2Pixel(aPoint.getStartTime());
				double endPixel = time2Pixel(aPoint.getEndTime());

				for (double k=startPixel; k<endPixel ; k++) {
					this.getDrawCanvas().getGraphicsContext2D().strokeLine(k, 0, k, this.getDrawCanvas().getHeight());
				}
			}
		}
	}

	/**
	 * Convert a time in millis to a pixel on the canvas. 
	 * @param time
	 * @return
	 */
	private double time2Pixel(long time) {
		double timeRangemillis  = this.getMaxVal() - this.getMinVal();

		double frac = ((double) (time - dataMapControl.getFirstTime()))/timeRangemillis;

		return frac*this.getDrawCanvas().getWidth();
	}

	
	private long pixel2Time(double pixel) {
		
		double frac = pixel/this.getDrawCanvas().getWidth();
	
		double timeRangemillis  = this.getMaxVal() - this.getMinVal();

		long timeMillis = (long) (frac*timeRangemillis) + dataMapControl.getFirstTime();

		return timeMillis;
	}

}


