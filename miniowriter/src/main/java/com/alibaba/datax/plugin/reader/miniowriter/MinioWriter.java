package com.alibaba.datax.plugin.reader.miniowriter;

import com.alibaba.datax.common.plugin.RecordReceiver;
import com.alibaba.datax.common.spi.Writer;
import com.alibaba.datax.common.util.Configuration;

import java.util.List;

/**
 * @author Sub.
 * @version 1.0
 * @className MinioWriter
 * @description: TODO
 * @since 2025/10/10 17:29
 */
public class MinioWriter extends Writer {

    public static class Job extends Writer.Job{

        @Override
        public void init() {

        }

        @Override
        public void destroy() {

        }

        @Override
        public List<Configuration> split(int mandatoryNumber) {
            return null;
        }
    }

    public static class Task extends Writer.Task{

        @Override
        public void init() {

        }

        @Override
        public void destroy() {

        }

        @Override
        public void startWrite(RecordReceiver lineReceiver) {

        }
    }
}
