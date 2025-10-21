package com.alibaba.datax.plugin.reader.dmreader;

import com.alibaba.datax.common.exception.DataXException;
import com.alibaba.datax.common.plugin.RecordSender;
import com.alibaba.datax.common.spi.Reader;
import com.alibaba.datax.common.util.Configuration;
import com.alibaba.datax.plugin.rdbms.reader.CommonRdbmsReader;
import com.alibaba.datax.plugin.rdbms.reader.Constant;
import com.alibaba.datax.plugin.rdbms.util.DBUtilErrorCode;
import com.alibaba.datax.plugin.rdbms.util.DataBaseType;

import java.util.List;

/**
 * @author Sub.
 * @version 1.0
 * @className DmReader
 * @description: 达梦数据库 Reader插件
 * @since 2025/10/9 11:37
 */
public class DmReader extends Reader {

    public static final DataBaseType DATABASE_TYPE = DataBaseType.DM;

    public static final int Default_Fetch_Size = 10000;

    /**
     * 实现 Reader.Job 内部类：
     * Job是DataX用以描述从一个源头到一个目的端的同步作业，是DataX数据同步的最小业务单元。
     * 比如：从一张mysql的表同步到odps的一个表的特定分区。
     */
    public static class Job extends Reader.Job{

        private Configuration originalConfig;
        private CommonRdbmsReader.Job commonRdbmsReaderMaster;

        /**
         * init`: Job对象初始化工作，
         * 此时可以通过`super.getPluginJobConf()`获取与本插件相关的配置。
         * 读插件获得配置中`reader`部分，写插件获得`writer`部分。
         */
        @Override
        public void init() {
            this.originalConfig = super.getPluginJobConf();
            Integer fetchSize = this.originalConfig.getInt(Constant.FETCH_SIZE, Default_Fetch_Size);
            if (fetchSize < 1) {
                throw DataXException.asDataXException(DBUtilErrorCode.REQUIRED_VALUE,
                        String.format("您配置的fetchSize有误，根据DataX的设计，fetchSize : [%d] 设置值不能小于 1.", fetchSize));
            }
            this.originalConfig.set(Constant.FETCH_SIZE,fetchSize);

            this.commonRdbmsReaderMaster = new CommonRdbmsReader.Job(DATABASE_TYPE);
            this.commonRdbmsReaderMaster.init(this.originalConfig);
        }

        /**
         * prepare`: 全局准备工作，比如odpswriter清空目标表。
         */
        @Override
        public void prepare() {
            super.prepare();
        }


        /**
         * `split`: 拆分`Task`。
         * 参数`adviceNumber`框架建议的拆分数，一般是运行时所配置的并发度。
         * 值返回的是`Task`的配置列表。
         */
        @Override
        public List<Configuration> split(int adviceNumber) {
            return this.commonRdbmsReaderMaster.split(this.originalConfig,adviceNumber);
        }


        /**
         * `post`: 全局的后置工作，比如mysqlwriter同步完影子表后的rename操作。
         */
        @Override
        public void post() {
            this.commonRdbmsReaderMaster.post(this.originalConfig);
        }

        /**
         * destroy`: Job对象自身的销毁工作。
         */
        @Override
        public void destroy() {
            this.commonRdbmsReaderMaster.destroy(this.originalConfig);

        }
    }

    /**
     * 实现 Reader.Task内部类 ：
     * Task`是为最大化而把`Job`拆分得到的最小执行单元。
     * 比如：读一张有1024个分表的mysql分库分表的`Job`，拆分成1024个读`Task`，用若干个并发执行。
     */
    public static class Task extends Reader.Task{

        private Configuration readerSliceConfig;
        private CommonRdbmsReader.Task commonRdbmsReaderSlave;

        /**
         * Task对象的初始化。
         * 此时可以通过`super.getPluginJobConf()`获取与本`Task`相关的配置。
         * 这里的配置是`Job`的`split`方法返回的配置列表中的其中一个。
         */
        @Override
        public void init() {
            this.readerSliceConfig = super.getPluginJobConf();
            this.commonRdbmsReaderSlave = new CommonRdbmsReader.Task(DATABASE_TYPE,super.getTaskGroupId(),super.getTaskId());
            this.commonRdbmsReaderSlave.init(this.readerSliceConfig);
        }

        /**
         * prepare`：局部的准备工作。
         */
        @Override
        public void prepare() {
            super.prepare();
        }

        /**
         * startRead`: 从数据源读数据，写入到`RecordSender`中。
         * `RecordSender`会把数据写入连接Reader和Writer的缓存队列。
         * @param recordSender
         */
        @Override
        public void startRead(RecordSender recordSender) {
            int fetchSize = this.readerSliceConfig.getInt(Constant.FETCH_SIZE);


            this.commonRdbmsReaderSlave.startRead(this.readerSliceConfig,
                    recordSender,
                    super.getTaskPluginCollector(),
                    fetchSize);
        }

        /**
         * post:局部的后置工作。
         */
        @Override
        public void post() {
            this.commonRdbmsReaderSlave.post(this.readerSliceConfig);
        }

        /**
         * destroy`: Task象自身的销毁工作。
         */
        @Override
        public void destroy() {
            this.commonRdbmsReaderSlave.destroy(this.readerSliceConfig);
        }
    }


}
