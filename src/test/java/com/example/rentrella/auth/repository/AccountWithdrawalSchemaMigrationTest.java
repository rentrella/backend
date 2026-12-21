package com.example.rentrella.auth.repository;

import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.sql.SQLException;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccountWithdrawalSchemaMigrationTest {

    @Test
    void 기존_운영_스키마의_외래_키_컬럼이_null을_허용하고_기록은_유지된다() throws SQLException {
        DriverManagerDataSource dataSource = legacyDataSource();
        try (var connection = dataSource.getConnection()) {
            JdbcTemplate jdbc = new JdbcTemplate(dataSource);
            jdbc.execute("create table users (user_id bigint primary key)");
            jdbc.execute("create table rentals (id bigint primary key)");
            jdbc.execute("""
                    create table inquiries (id bigint primary key, user_user_id bigint not null,
                        foreign key (user_user_id) references users(user_id))
                    """);
            jdbc.execute("""
                    create table umbrella_loss_reports (id bigint primary key,
                        reporter_user_id bigint not null, rental_id bigint not null,
                        foreign key (reporter_user_id) references users(user_id),
                        foreign key (rental_id) references rentals(id))
                    """);
            jdbc.update("insert into users values (1)");
            jdbc.update("insert into rentals values (10)");
            jdbc.update("insert into inquiries values (1, 1)");
            jdbc.update("insert into umbrella_loss_reports values (1, 1, 10)");

            AccountWithdrawalSchemaMigration migration = new AccountWithdrawalSchemaMigration(dataSource);
            migration.run(new DefaultApplicationArguments());
            migration.run(new DefaultApplicationArguments());

            assertThat(jdbc.queryForObject("select user_user_id from inquiries where id=1", Long.class)).isEqualTo(1L);
            assertThat(jdbc.queryForObject("select reporter_user_id from umbrella_loss_reports where id=1", Long.class)).isEqualTo(1L);
            jdbc.update("update inquiries set user_user_id = null where id=1");
            jdbc.update("update umbrella_loss_reports set reporter_user_id = null, rental_id = null where id=1");
            jdbc.update("delete from rentals where id=10");
            jdbc.update("delete from users where user_id=1");

            assertThat(jdbc.queryForObject("select count(*) from inquiries", Long.class)).isEqualTo(1L);
            assertThat(jdbc.queryForObject("select count(*) from umbrella_loss_reports", Long.class)).isEqualTo(1L);
        }
    }

    @Test
    void 예상한_외래_키_컬럼이_없으면_조용히_건너뛰지_않는다() throws SQLException {
        DriverManagerDataSource dataSource = legacyDataSource();
        try (var connection = dataSource.getConnection()) {
            new JdbcTemplate(dataSource).execute("create table inquiries (id bigint primary key, user_id bigint not null)");

            AccountWithdrawalSchemaMigration migration = new AccountWithdrawalSchemaMigration(dataSource);
            assertThatThrownBy(() -> migration.run(new DefaultApplicationArguments()))
                    .isInstanceOf(SQLException.class)
                    .hasMessageContaining("inquiries.user_user_id");
        }
    }

    private DriverManagerDataSource legacyDataSource() {
        return new DriverManagerDataSource("jdbc:h2:mem:withdrawal_" + UUID.randomUUID() + ";MODE=MySQL", "sa", "");
    }
}
