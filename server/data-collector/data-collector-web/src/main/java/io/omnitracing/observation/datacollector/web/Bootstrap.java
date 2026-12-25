package io.omnitracing.observation.datacollector.web;

import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * @create 2024/11/21 16:11
 */
@EnableAsync
@EnableScheduling
@SpringBootApplication
@MapperScan("io.omnitracing.observation.datacollector.web.mapper")
@Slf4j
public class Bootstrap {

    public static void main(String[] args) {
        SpringApplication.run(Bootstrap.class, args);
        printBuddha();
    }

    private static void printBuddha() {
        String banner = "\n"
                + "                                 _oo8oo_\n"
                + "                                o8888888o\n"
                + "                                88' . '88\n"
                + "                                (| -_- |)\n"
                + "                                0\\  =  /0\n"
                + "                              ___/'==='\\___\n"
                + "                            .' \\\\|     |// '.\n"
                + "                           / \\\\|||  :  |||// \\\n"
                + "                          / _||||| -:- |||||_ \\\n"
                + "                         |   | \\\\\\  -  /// |   |\n"
                + "                         | \\_|  ''\\---/''  |_/ |\n"
                + "                         \\  .-\\__  '-'  __/-.  /\n"
                + "                       ___'. .'  /--.--\\  '. .'___\n"
                + "                    .'' '<  '.___\\_<|>_/___.'  >' ''.\n"
                + "                   | | :  `- \\`.:`\\ _ /`:.`/ -`  : | |\n"
                + "                   \\  \\ `-.   \\_ __\\ /__ _/   .-` /  /\n"
                + "               =====`-.____`.___ \\_____/ ___.`____.-`=====\n"
                + "                      Buddha Bless. No Bug Forever.\n";
        log.info(banner);
    }
}
