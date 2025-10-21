package com.alibaba.datax.plugin.reader.dmwriter;

import com.alibaba.datax.common.exception.DataXException;
import com.alibaba.datax.common.plugin.RecordReceiver;
import com.alibaba.datax.common.spi.Writer;
import com.alibaba.datax.common.util.Configuration;
import com.alibaba.datax.plugin.rdbms.util.DBUtilErrorCode;
import com.alibaba.datax.plugin.rdbms.util.DataBaseType;
import com.alibaba.datax.plugin.rdbms.writer.CommonRdbmsWriter;
import com.alibaba.datax.plugin.rdbms.writer.Key;

import java.util.List;

/**
 * @author Sub.
 * @version 1.0
 * @className DmWriter
 * @description: 达梦写
 * @since 2025/10/9 14:37
 */
public class DmWriter extends Writer {

    public static final DataBaseType DATABASE_TYPE = DataBaseType.DM;


    public static class Job extends Writer.Job{

        private Configuration originalConfig = null;
        private CommonRdbmsWriter.Job commonRdbmsWriterMaster;

        /**
         * init`: Job对象初始化工作，
         * 此时可以通过`super.getPluginJobConf()`获取与本插件相关的配置。
         * 读插件获得配置中`reader`部分，写插件获得`writer`部分。
         */
        @Override
        public void init() {
            this.originalConfig = super.getPluginJobConf();
            // warn：not like mysql, DM only support insert mode, don't use
            String writeMode = this.originalConfig.getString(Key.WRITE_MODE);
            if (null != writeMode) {
                throw DataXException.asDataXException(DBUtilErrorCode.CONF_ERROR,
                        String.format("写入模式(writeMode)配置有误. 因为DM不支持配置参数项 writeMode: %s, DM仅使用insert sql 插入数据. 请检查您的配置并作出修改.", writeMode));
            }


            this.commonRdbmsWriterMaster = new CommonRdbmsWriter.Job(DATABASE_TYPE);
            this.commonRdbmsWriterMaster.init(this.originalConfig);

        }


        /**
         * `prepare`: 全局准备工作，比如odpswriter清空目标表。
         */
        @Override
        public void prepare() {
            this.commonRdbmsWriterMaster.prepare(this.originalConfig);
        }


        /**
         * `split`: 拆分`Task`。
         * 参数`adviceNumber`框架建议的拆分数，一般是运行时所配置的并发度。
         * 值返回的是`Task`的配置列表。
         */
        @Override
        public List<Configuration> split(int mandatoryNumber) {
            return this.commonRdbmsWriterMaster.split(this.originalConfig, mandatoryNumber);
        }

        /**
         * `post`: 全局的后置工作，比如mysqlwriter同步完影子表后的rename操作。
         */
        @Override
        public void post() {
            this.commonRdbmsWriterMaster.post(this.originalConfig);
        }


        /**
         * `destroy`: Job对象自身的销毁工作。
         */
        @Override
        public void destroy() {
            this.commonRdbmsWriterMaster.destroy(this.originalConfig);
        }
    }

    public static class Task extends Writer.Task{

        private Configuration writerSliceConfig;
        private CommonRdbmsWriter.Task commonRdbmsWriterSlave;

        /**
         * Task对象的初始化。
         * 此时可以通过`super.getPluginJobConf()`获取与本`Task`相关的配置。
         * 这里的配置是`Job`的`split`方法返回的配置列表中的其中一个。
         */
        @Override
        public void init() {
            this.writerSliceConfig = super.getPluginJobConf();
            this.commonRdbmsWriterSlave = new CommonRdbmsWriter.Task(DATABASE_TYPE){
                @Override
                public String calcValueHolder(String columnType){
                    if("serial".equalsIgnoreCase(columnType)){
                        return "?::int";
                    }else if("bit".equalsIgnoreCase(columnType)){
                        return "?::bit varying";
                    }
                    return "?::" + columnType;
                }
            };

            this.commonRdbmsWriterSlave.init(this.writerSliceConfig);

        }
        /**
         * `prepare`：局部的准备工作。
         */
        @Override
        public void prepare() {
            this.commonRdbmsWriterSlave.prepare(this.writerSliceConfig);
        }


        /**
         * `startWrite`：从`RecordReceiver`中读取数据，写入目标数据源。
         * `RecordReceiver`中的数据来自Reader和Writer之间的缓存队列。
         * @param recordReceiver
         */
        @Override
        public void startWrite(RecordReceiver recordReceiver) {
            this.commonRdbmsWriterSlave.startWrite(recordReceiver, this.writerSliceConfig, super.getTaskPluginCollector());
        }

        /**
         * post:局部的后置工作。
         */
        @Override
        public void post() {
            this.commonRdbmsWriterSlave.post(this.writerSliceConfig);
        }

        /**
         * destroy`: Task象自身的销毁工作。
         */
        @Override
        public void destroy() {
            this.commonRdbmsWriterSlave.destroy(this.writerSliceConfig);
        }


    }
}
